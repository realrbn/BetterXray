plugins {
    id("dev.kikugie.stonecutter")
    id("net.fabricmc.fabric-loom") version "1.19.7" apply false
    id("net.neoforged.moddev") version "2.0.148" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.148" apply false
    id("net.minecraftforge.gradle") version "7.0.40" apply false
}

stonecutter active "26.3" /* [SC] DO NOT EDIT */

tasks.register("buildAll") {
    group = "build"
    description = "Builds every supported Minecraft version."
    dependsOn(stonecutter.versions.map { ":${it.project}:build" })
}

// Source-level renames between Minecraft generations. Stonecutter rewrites them when the
// active version changes; they keep the shared code free of trivial version conditions.
stonecutter parameters {
    val v = current.version
    // Loader of the current target: "<minecraft>-neoforge" builds with NeoForge, "<minecraft>-forge" with Forge.
    val loader = when {
        current.project.endsWith("-neoforge") -> "neoforge"
        current.project.endsWith("-forge") -> "forge"
        else -> "fabric"
    }
    constants.match(loader, "fabric", "neoforge", "forge")
    constants.put("irisSupport", (loader == "fabric" && eval(v, ">=26.3")) ||
        (loader == "neoforge" && eval(v, ">=26.4")))
    // 1.21.11 renamed ResourceLocation to Identifier (Mojang mappings).
    replacements.regex(eval(v, ">=1.21.11")) {
        replace("\\bResourceLocation\\b", "Identifier")
        reverse("\\bIdentifier\\b", "ResourceLocation")
    }
    // 26.1 renamed GuiGraphics to GuiGraphicsExtractor and its drawing methods.
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bGuiGraphics\\b", "GuiGraphicsExtractor")
        reverse("\\bGuiGraphicsExtractor\\b", "GuiGraphics")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bg\\.drawString\\(", "g.text(")
        reverse("\\bg\\.text\\(", "g.drawString(")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bg\\.drawCenteredString\\(", "g.centeredText(")
        reverse("\\bg\\.centeredText\\(", "g.drawCenteredString(")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bg\\.renderOutline\\(", "g.outline(")
        reverse("\\bg\\.outline\\(", "g.renderOutline(")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bg\\.renderItem\\(", "g.item(")
        reverse("\\bg\\.item\\(", "g.renderItem(")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bvoid render\\((GuiGraphics\\w*) g\\b", "void extractRenderState(GuiGraphicsExtractor g")
        reverse("\\bvoid extractRenderState\\((GuiGraphics\\w*) g\\b", "void render(GuiGraphics g")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bsuper\\.render\\(g,", "super.extractRenderState(g,")
        reverse("\\bsuper\\.extractRenderState\\(g,", "super.render(g,")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bvoid renderContent\\((GuiGraphics\\w*) g\\b", "void extractContent(GuiGraphicsExtractor g")
        reverse("\\bvoid extractContent\\((GuiGraphics\\w*) g\\b", "void renderContent(GuiGraphics g")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\bvoid renderWidget\\((GuiGraphics\\w*) g\\b", "void extractWidgetRenderState(GuiGraphicsExtractor g")
        reverse("\\bvoid extractWidgetRenderState\\((GuiGraphics\\w*) g\\b", "void renderWidget(GuiGraphics g")
    }
    // 26.4 dropped the mouse position and partial tick from the GUI render methods; they come from
    // the GuiGraphicsExtractor now. The overrides keep their locals, so the bodies stay shared.
    val guiLocals = "int mx = g.mouseX(), my = g.mouseY(); float delta = g.partialTicks();"
    replacements.regex(eval(v, ">=26.4")) {
        replace("\\bvoid extractRenderState\\(GuiGraphicsExtractor g, int mx, int my, float delta\\) \\{",
            "void extractRenderState(GuiGraphicsExtractor g) { $guiLocals")
        reverse("\\bvoid extractRenderState\\(GuiGraphicsExtractor g\\) \\{ \\Q$guiLocals\\E",
            "void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {")
    }
    replacements.regex(eval(v, ">=26.4")) {
        replace("\\bvoid extractWidgetRenderState\\(GuiGraphicsExtractor g, int mx, int my, float delta\\) \\{",
            "void extractWidgetRenderState(GuiGraphicsExtractor g) { $guiLocals")
        reverse("\\bvoid extractWidgetRenderState\\(GuiGraphicsExtractor g\\) \\{ \\Q$guiLocals\\E",
            "void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {")
    }
    replacements.regex(eval(v, ">=26.4")) {
        replace("\\bvoid extractContent\\(GuiGraphicsExtractor g, int mx, int my, boolean hovered, float delta\\) \\{",
            "void extractContent(GuiGraphicsExtractor g, boolean hovered) { $guiLocals")
        reverse("\\bvoid extractContent\\(GuiGraphicsExtractor g, boolean hovered\\) \\{ \\Q$guiLocals\\E",
            "void extractContent(GuiGraphicsExtractor g, int mx, int my, boolean hovered, float delta) {")
    }
    replacements.regex(eval(v, ">=26.4")) {
        replace("\\bsuper\\.extractRenderState\\(g, mx, my, delta\\)", "super.extractRenderState(g)")
        reverse("\\bsuper\\.extractRenderState\\(g\\)", "super.extractRenderState(g, mx, my, delta)")
    }
    // 26.1 moved the level/camera render states into renderer.state.level.
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\brenderer\\.state\\.CameraRenderState\\b", "renderer.state.level.CameraRenderState")
        reverse("\\brenderer\\.state\\.level\\.CameraRenderState\\b", "renderer.state.CameraRenderState")
    }
    replacements.regex(eval(v, ">=26.1")) {
        replace("\\brenderer\\.state\\.LevelRenderState\\b", "renderer.state.level.LevelRenderState")
        reverse("\\brenderer\\.state\\.level\\.LevelRenderState\\b", "renderer.state.LevelRenderState")
    }
}
