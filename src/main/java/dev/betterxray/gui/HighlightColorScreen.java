package dev.betterxray.gui;

import dev.betterxray.compat.Mc;
import dev.betterxray.config.XRayConfig;
import dev.betterxray.config.XRayConfigManager;
import dev.betterxray.render.StructureFinder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Highlight color of one block, or box color of one structure group. The entry follows its
 * fallback color (the global highlight color, or the structure's generated color) until a palette
 * color or the RGB sliders give it its own; the reset button removes that override again.
 */
public final class HighlightColorScreen extends PanelScreen {
    private final Screen parent;
    private final String id;
    /** Map that holds the own colors of this kind of entry; {@link #id} is the key. */
    private final Supplier<Map<String, Integer>> colors;
    private final IntSupplier effectiveColor;
    private final String inheritKey, resetKey, resetTooltipKey;
    private int titleY;
    private Button colorButton;
    private Button globalButton;
    private boolean sliderChanged;

    public HighlightColorScreen(Screen parent, Block block) {
        this(parent, BuiltInRegistries.BLOCK.getKey(block).toString(), block.getName());
    }

    /** {@code id}: block ID or block tag ({@code #c:ores}); a tag's color applies to its blocks without an own color. */
    public HighlightColorScreen(Screen parent, String id, Component name) {
        this(parent, id, Component.translatable("screen.betterxray.highlight_color", name), () -> config().highlightBlockColors,
            () -> config().highlightColor(id), "option.betterxray.highlight_inherit",
            "button.betterxray.highlight_use_global", "tooltip.betterxray.highlight_use_global");
    }

    /** Box and tracer color of a Structure Finder group. */
    public HighlightColorScreen(Screen parent, StructureFinder.Group group) {
        this(parent, group.key(), Component.translatable("screen.betterxray.structure_color", group.name()),
            () -> config().structureColors, group::color, "option.betterxray.structure_color_default",
            "button.betterxray.structure_color_default", "tooltip.betterxray.structure_color_default");
    }

    private HighlightColorScreen(Screen parent, String id, Component title, Supplier<Map<String, Integer>> colors, IntSupplier effectiveColor,
                                 String inheritKey, String resetKey, String resetTooltipKey) {
        super(title);
        this.parent = parent;
        this.id = id;
        this.colors = colors;
        this.effectiveColor = effectiveColor;
        this.inheritKey = inheritKey;
        this.resetKey = resetKey;
        this.resetTooltipKey = resetTooltipKey;
    }

    private static XRayConfig config() { return XRayConfigManager.get(); }
    private int color() { return effectiveColor.getAsInt() | 0xff000000; }
    private boolean inherits() { return !colors.get().containsKey(id); }
    private void setColor(int color) {
        putColor(color);
        saveColor();
    }
    private void saveColor() {
        XRayConfigManager.save();
        sliderChanged = false;
    }
    /** Without saving, for the sliders; {@link #removed()} saves. */
    private void putColor(int color) { colors.get().put(id, color | 0xff000000); }

    private Component colorLabel() {
        Component name = Labels.colorName(color());
        return Component.translatable("option.betterxray.esp_color",
            inherits() ? Component.translatable(inheritKey, name) : name);
    }

    @Override protected void init() { titleY = initColorControls(this::buildControls); }

    private GuiLayout.Panel buildControls(int width, GuiLayout metrics) {
        var panel = new GuiLayout.Panel(width);
        colorButton = Button.builder(colorLabel(), b -> {
            setColor(Labels.nextColor(color()));
            rebuildWidgets();
        }).build();
        colorButton.setTooltip(Tooltip.create(Component.translatable("option.betterxray.esp_color_hint")));
        globalButton = Button.builder(Component.translatable(resetKey), b -> {
            colors.get().remove(id);
            saveColor();
            rebuildWidgets();
        }).build();
        globalButton.setTooltip(Tooltip.create(Component.translatable(resetTooltipKey)));
        globalButton.active = !inherits();
        int y = GuiLayout.row(0, 0, width, colorButton, globalButton) + metrics.rowGap;
        panel.add(colorButton); panel.add(globalButton);
        for (int channel = 0; channel < 3; channel++) {
            var slider = new ColorSlider(width, channel, this::color, value -> {
                putColor(value);
                sliderChanged = true;
                colorButton.setMessage(colorLabel());
                globalButton.active = !inherits();
            });
            y = GuiLayout.row(0, y, width, slider) + metrics.rowGap;
            panel.add(slider);
        }
        panel.add(colorPreview(y, width, "option.betterxray.highlight_preview", this::color));
        return panel;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        //? if <1.20.2
        /*renderBackground(g);*/
        super.extractRenderState(g, mx, my, delta);
        GlassTheme.title(g, font, Component.literal(font.plainSubstrByWidth(title.getString(), Math.max(0, width - 16))), width / 2, titleY);
    }
    @Override public void onClose() { Mc.setScreen(minecraft, parent); }
    @Override public void removed() { if (sliderChanged) saveColor(); }
}
