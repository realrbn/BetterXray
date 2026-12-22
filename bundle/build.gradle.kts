// The all-in-one jar: every Fabric, NeoForge and Forge build in one file, so a release needs one upload.
// ./gradlew :bundle:bundleJar -> bundle/build/libs/betterxray-<version>.jar
//
// Fabric Loader picks the nested jar whose "minecraft" dependency matches (fabric.mod.json, "jars").
// NeoForge and Forge ignore the Minecraft version of nested mods; the locators in src/neoforge and
// src/forge unpack and add the matching build there. The builds themselves stay unchanged.
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.security.MessageDigest
import java.util.HexFormat
import java.util.Properties
import java.util.zip.ZipFile

plugins { java }

repositories {
    mavenCentral()
    maven("https://maven.neoforged.net/releases")
    maven("https://maven.minecraftforge.net/")
}

// One locator class per loader has to run on all its versions: compiled against the oldest one.
val neoforge = sourceSets.create("neoforge") { compileClasspath += sourceSets.main.get().output }
val forge = sourceSets.create("forge") { compileClasspath += sourceSets.main.get().output }

dependencies {
    val slf4j = "org.slf4j:slf4j-api:2.0.17"
    compileOnly(slf4j)
    "neoforgeCompileOnly"("net.neoforged.fancymodloader:loader:4.0.44") { isTransitive = false }
    "neoforgeCompileOnly"("org.apache.maven:maven-artifact:3.8.8") { isTransitive = false }
    "forgeCompileOnly"("net.minecraftforge:fmlloader:1.20.1-47.4.10") { isTransitive = false }
    "forgeCompileOnly"("net.minecraftforge:forgespi:7.0.1") { isTransitive = false }
    "forgeCompileOnly"("cpw.mods:securejarhandler:2.1.10") { isTransitive = false }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = if (name == "compileNeoforgeJava") 21 else 17
}

class Build(val node: String, val loader: String, val minecraft: List<String>, val jar: File)

// Every target below versions/. A target whose version another one of the same loader already covers through
// minecraft_dependency (26.4 through 26.4.1) is left out.
val targets = rootDir.resolve("versions").listFiles()!!.filter { it.resolve("gradle.properties").isFile }.associate { dir ->
    dir.name to Properties().apply { dir.resolve("gradle.properties").reader().use { load(it) } }
}
val modVersion = targets.values.map { it.getProperty("mod_version") }.distinct().singleOrNull()
    ?: throw GradleException("mod_version differs between versions/*/gradle.properties: the bundle needs one version")
version = modVersion

fun versionKey(minecraft: String) = minecraft.split('.').joinToString("") { it.padStart(4, '0') }
val builds = targets.map { (node, properties) ->
    val minecraft = node.substringBefore('-')
    val loader = node.substringAfter('-', "fabric")
    // Fabric's minecraft_dependency is a version predicate that only Fabric Loader has to understand.
    val covered = if (loader == "fabric") listOf(minecraft)
        else (properties.getProperty("minecraft_dependency") ?: minecraft).split(',').map { it.trim() }
    Build(node, loader, covered, rootDir.resolve("versions/$node/build/libs/betterxray-$node-$modVersion.jar"))
}.sortedBy { versionKey(it.node.substringBefore('-')) }.let { all ->
    all.filter { build ->
        all.none { it !== build && it.loader == build.loader && it.minecraft.size > build.minecraft.size && it.minecraft.containsAll(build.minecraft) }
    }
}
fun pathOf(build: Build) = "META-INF/betterxray/${build.loader}/${build.jar.name}"

val bundleMetadata = tasks.register("bundleMetadata") {
    dependsOn(builds.map { ":${it.node}:assemble" })
    inputs.files(builds.map { it.jar })
    inputs.property("version", modVersion)
    val output = layout.buildDirectory.dir("bundleMetadata")
    outputs.dir(output)
    doLast {
        val index = sortedMapOf<String, String>()
        for (build in builds.filter { it.loader != "fabric" }) {
            build.minecraft.forEach { index["${build.loader}.$it"] = pathOf(build) }
            index["${build.loader}.newest"] = pathOf(build)
            index[pathOf(build)] = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(build.jar.readBytes()))
        }
        val dir = output.get().asFile
        dir.resolve("META-INF/betterxray").mkdirs()
        dir.resolve("META-INF/betterxray/index.properties").writeText(index.entries.joinToString("") { "${it.key}=${it.value}\n" })

        val fabric = builds.filter { it.loader == "fabric" }
        val minecraft = fabric.map { build ->
            ZipFile(build.jar).use { zip ->
                val json = JsonSlurper().parse(zip.getInputStream(zip.getEntry("fabric.mod.json"))) as Map<*, *>
                (json["depends"] as Map<*, *>)["minecraft"]
            }
        }
        dir.resolve("fabric.mod.json").writeText(JsonOutput.prettyPrint(JsonOutput.toJson(linkedMapOf(
            "schemaVersion" to 1,
            "id" to "betterxray_bundle",
            "version" to modVersion,
            "name" to "Better X-Ray (all versions)",
            "description" to "Contains Better X-Ray for every supported Minecraft version; only the matching one is loaded.",
            "authors" to listOf("realrbn"),
            "license" to "MIT",
            "icon" to "icon.png",
            "environment" to "client",
            // Named here as well, so an unsupported Minecraft version gets one clear message.
            "depends" to mapOf("minecraft" to minecraft, "betterxray" to "*"),
            "jars" to fabric.map { mapOf("file" to pathOf(it)) },
            // Mod Menu hides libraries by default: players see only the real Better X-Ray entry.
            "custom" to mapOf("modmenu" to mapOf("badges" to listOf("library"), "update_checker" to false))
        ))) + "\n")
    }
}

val bundleJar = tasks.register<Jar>("bundleJar") {
    group = "build"
    description = "Builds every target and packs them into one jar for Fabric, NeoForge and Forge."
    archiveBaseName = "betterxray"
    from(sourceSets.main.get().output, neoforge.output, forge.output)
    from(bundleMetadata)
    from(rootProject.file("LICENSE")) { rename { "LICENSE_betterxray" } }
    from(rootProject.file("src/main/resources/assets/betterxray/icon.png"))
    for (build in builds) from(build.jar) { into("META-INF/betterxray/${build.loader}") }
    manifest.attributes("Automatic-Module-Name" to "dev.betterxray.bundle", "Implementation-Version" to modVersion)
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    doFirst {
        val missing = builds.filter { !it.jar.isFile }
        if (missing.isNotEmpty()) throw GradleException("Missing builds: ${missing.joinToString { it.jar.path }}")
    }
}
// Only the bundle is an artifact of this project.
tasks.jar { enabled = false }
tasks.assemble { dependsOn(bundleJar) }
