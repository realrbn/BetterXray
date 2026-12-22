// NeoForge targets ("<minecraft>-neoforge" in settings.gradle.kts). The shared src tree is the same
// as for Fabric; Stonecutter's "fabric"/"neoforge" constants select the loader-specific code.
plugins {
    id("net.neoforged.moddev")
}

val minecraftVersion = sc.current.version
version = property("mod_version") as String
group = property("group") as String
base.archivesName = "betterxray-$minecraftVersion-neoforge"

val javaVersion = property("java_version").toString().toInt()

java {
    toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "1000"))
}

repositories {
    maven("https://api.modrinth.com/maven")
}

// Development validation fixture (separate mod "betterxray_validation", never in the release jar).
val validation = sourceSets.create("neoforgeValidation") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}
configurations.named("neoforgeValidationImplementation") { extendsFrom(configurations.implementation.get()) }
configurations.named("neoforgeValidationCompileOnly") { extendsFrom(configurations.compileOnly.get()) }
tasks.named<ProcessResources>("processNeoforgeValidationResources") { exclude("META-INF/mods.toml", "pack.mcmeta") }

// Sodium ships as a container jar with its own mod locator: compile against its extracted inner
// jars; dev runs install the real release jar into run/mods exactly like a player would (-Psodium).
val sodiumBundle = configurations.create("sodiumBundle") { isTransitive = false }
val irisJar = configurations.create("irisJar") { isTransitive = false }
val irisVersion = findProperty("iris_version") as String?

val extractSodium = tasks.register<Copy>("extractSodium") {
    from({ zipTree(sodiumBundle.singleFile) }) {
        include("META-INF/jarjar/*.jar")
        eachFile { path = name }
    }
    includeEmptyDirs = false
    into(layout.buildDirectory.dir("sodium-libs"))
}

// -Pentityculling installs Entity Culling the same way (EntityCullingCompat reaches it by reflection).
val entityCullingJar = configurations.create("entityCullingJar") { isTransitive = false }

val syncDevMods = tasks.register("syncDevMods") {
    val withIris = irisVersion != null && project.hasProperty("iris")
    val withSodium = project.hasProperty("sodium") || withIris
    if (withIris) inputs.files(irisJar)
    val withEntityCulling = project.hasProperty("entityculling")
    if (withEntityCulling) inputs.files(entityCullingJar)
    val runDirs = listOf(project.file("run"), project.file("run-validation"))
    if (withSodium) inputs.files(sodiumBundle)
    outputs.upToDateWhen { false }
    doLast {
        for (runDir in runDirs) {
            val modsDir = runDir.resolve("mods")
            modsDir.mkdirs()
            modsDir.listFiles()?.filter { it.name.startsWith("sodium-") }?.forEach { it.delete() }
            if (withSodium) project.copy { from(sodiumBundle); into(modsDir) }
            // Only manage the Iris copy installed by this task.
            if (withIris) project.copy { from(irisJar); rename { "iris-betterxray-dev.jar" }; into(modsDir) }
            else if (irisVersion != null) modsDir.resolve("iris-betterxray-dev.jar").delete()
            modsDir.listFiles()?.filter { it.name.startsWith("entityculling-") }?.forEach { it.delete() }
            if (withEntityCulling) project.copy { from(entityCullingJar); into(modsDir) }
            // Dev runs enable NeoForge's Blaze3D validation layer (off in production). Its wrapped
            // textures crash Sodium's chunk renderer (cast to GlTexture), so it stays off with Sodium.
            val clientConfig = runDir.resolve("config/neoforge-client.toml")
            val setting = "enableB3DValidationLayer = ${!withSodium}"
            val pattern = Regex("(?m)^enableB3DValidationLayer\\s*=.*$")
            if (clientConfig.exists()) clientConfig.writeText(clientConfig.readText().replace(pattern, setting))
            else if (withSodium) { clientConfig.parentFile.mkdirs(); clientConfig.writeText(setting + "\n") }
        }
    }
}

dependencies {
    sodiumBundle("maven.modrinth:sodium:${property("sodium_version")}")
    if (irisVersion != null) {
        irisJar("maven.modrinth:iris:$irisVersion")
        compileOnly(files(irisJar))
    }
    if (project.hasProperty("entityculling")) entityCullingJar("maven.modrinth:entityculling:${property("entityculling_version")}")
    compileOnly(fileTree(layout.buildDirectory.dir("sodium-libs")) { include("*.jar") }.builtBy(extractSodium))
}

// -PupdateCheck[=<file>]: the normal client run reads update-check.json from a local file instead of
// GitHub Pages (default run/update-check.json in the repository root), to test the menu message.
val localUpdateCheck = (findProperty("updateCheck") as String?)
    ?.let { if (it.isBlank()) rootProject.file("run/update-check.json") else rootProject.file(it) }?.absolutePath

// All-in-one jar (bundle/build.gradle.kts) like a player installs it: ./gradlew :<target>:runBundleValidation
// has no project classes on the classpath, only the bundle and the fixture as jars in run-bundle/mods.
val bundleRun = sourceSets.create("bundleRun")
val validationJar = tasks.register<Jar>("validationJar") {
    from(validation.output)
    archiveClassifier = "validation"
    destinationDirectory = layout.buildDirectory.dir("validation")
}
val installBundle = tasks.register<Sync>("installBundle") {
    dependsOn(":bundle:bundleJar")
    from(rootProject.file("bundle/build/libs/betterxray-$version.jar"), validationJar)
    into(layout.projectDirectory.dir("run-bundle/mods"))
}

neoForge {
    version = property("neo_version").toString()
    addModdingDependenciesTo(validation)
    addModdingDependenciesTo(bundleRun)

    runs {
        configureEach {
            gameDirectory = project.file("run")
            systemProperty("forge.logging.console.level", "info")
        }
        register("client") {
            client()
            if (localUpdateCheck != null) systemProperty("betterxray.updateCheck.url", localUpdateCheck)
        }
        register("server") {
            server()
            // Own directory: client-only dev mods in run/mods (e.g. Sodium) must not reach the server.
            gameDirectory = project.file("run-server")
            programArgument("--nogui")
        }
        // Scripted client run with the fixture mod: ./gradlew :<target>:runValidation [-Psodium]
        register("validation") {
            client()
            gameDirectory = project.file("run-validation")
            systemProperty("betterxray.updateCheck.url", "off")
            // -PonlyWireframe: only the Wireframe steps (NeoForgeValidation.ONLY_WIREFRAME).
            if (project.hasProperty("onlyWireframe")) systemProperty("betterxray.validation.only", "wireframe")
        }
    }

    runs.register("bundleValidation") {
        client()
        sourceSet = bundleRun
        gameDirectory = project.file("run-bundle")
        systemProperty("betterxray.updateCheck.url", "off")
    }

    mods {
        register("betterxray") {
            sourceSet(sourceSets.main.get())
        }
        register("betterxray_validation") {
            sourceSet(validation)
        }
    }
}

// Keep the validation mod out of the normal client/server runs.
afterEvaluate {
    val main = neoForge.mods.getByName("betterxray")
    neoForge.runs.named("client") { loadedMods.set(listOf(main)) }
    neoForge.runs.named("server") { loadedMods.set(listOf(main)) }
    neoForge.runs.named("bundleValidation") { loadedMods.set(emptyList()) }
    neoForge.runs.named("validation") { loadedMods.set(listOf(main, neoForge.mods.getByName("betterxray_validation"))) }
}

tasks.matching { it.name == "runClient" || it.name == "runValidation" }.configureEach { dependsOn(syncDevMods) }
tasks.matching { it.name == "runBundleValidation" }.configureEach { dependsOn(installBundle) }

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "minecraft_version" to (project.findProperty("minecraft_dependency") ?: minecraftVersion).toString(),
        "neo_version_range" to project.property("neo_version_range").toString(),
        "sodium_range" to project.property("sodium_range").toString(),
        "iris_mixins" to if (irisVersion != null) "[[mixins]]\nconfig=\"betterxray.iris.mixins.json\"" else "",
        "java_version" to javaVersion.toString(),
        // NeoForge 26.x reads the square mod icon from iconFile and warns about logoFile.
        "icon_key" to if (stonecutter.eval(minecraftVersion, ">=26.1")) "iconFile" else "logoFile"
    )
    props.forEach { (key, value) -> inputs.property(key, value) }
    filesMatching(listOf("META-INF/neoforge.mods.toml", "*.mixins.json")) { expand(props) }
    exclude("fabric.mod.json", "META-INF/mods.toml", "pack.mcmeta")
    // Core shader for faint block entities: only the JSON-shader era (before 1.21.2) uses it.
    if (stonecutter.eval(minecraftVersion, ">=1.21.2")) exclude("assets/betterxray/shaders/**")
    else exclude("assets/betterxray/shaders/core/faint_model_legacy.json")
}

tasks.withType<Jar>().configureEach {
    from(rootProject.file("LICENSE")) {
        rename { "LICENSE_${base.archivesName.get()}" }
    }
}
