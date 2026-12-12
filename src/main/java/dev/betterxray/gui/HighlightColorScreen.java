package dev.betterxray.gui;

import dev.betterxray.compat.Mc;
import dev.betterxray.config.XRayConfig;
import dev.betterxray.config.XRayConfigManager;
import dev.betterxray.render.StructureFinder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.narration.NarrationElementOutput;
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
public final class HighlightColorScreen extends Screen {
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

    @Override protected void init() {
        int panelWidth = GuiLayout.contentWidth(width, 310);
        var metrics = GuiLayout.COMPACT;
        titleY = ListScreens.titleY(metrics);
        var panel = buildControls(panelWidth, metrics);
        int top = ListScreens.controlsTop(metrics, font);
        int doneY = ListScreens.footerY(metrics, height);
        int space = Math.max(GuiLayout.BUTTON_HEIGHT, doneY - metrics.sectionGap - top);
        if (panel.getHeight() <= space) {
            panel.setPosition((width - panelWidth) / 2, top);
            panel.visitWidgets(this::addRenderableWidget);
        } else {
            panel = buildControls(Math.max(40, panelWidth - 2 * GuiLayout.SCROLLBAR_RESERVE), metrics);
            //? if >=1.21.11 {
            var scroll = new ScrollableLayout(minecraft, panel, space);
            // 1.21.11's constructor does not keep the max height; arrangeElements() would collapse the viewport to 0.
            //? if <26.1
            /*scroll.setMaxHeight(space);*/
            scroll.arrangeElements();
            //?} else {
            /*var scroll = new ScrollArea(panel, space);
            *///?}
            scroll.setPosition((width - scroll.getWidth()) / 2, top);
            //? if >=1.21.11 {
            scroll.visitWidgets(this::addRenderableWidget);
            //?} else {
            /*addRenderableWidget(scroll);
            *///?}
        }
        int doneWidth = Math.min(200, panelWidth);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
            .bounds((width - doneWidth) / 2, doneY, doneWidth, GuiLayout.BUTTON_HEIGHT).build());
    }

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
        int initial = color();
        for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - 8 * channel, index = channel;
            var slider = new AbstractSliderButton(0, 0, width, GuiLayout.BUTTON_HEIGHT, Component.empty(),
                ((initial >>> shift) & 255) / 255.0) {
                { updateMessage(); }
                @Override protected void updateMessage() {
                    setMessage(Component.translatable("option.betterxray.color." + index, (int)Math.round(value * 255)));
                }
                @Override protected void applyValue() {
                    putColor((color() & ~(255 << shift)) | ((int)Math.round(value * 255) << shift));
                    sliderChanged = true;
                    colorButton.setMessage(colorLabel());
                    globalButton.active = !inherits();
                }
            };
            y = GuiLayout.row(0, y, width, slider) + metrics.rowGap;
            panel.add(slider);
        }
        var preview = new AbstractWidget(0, y, width, 16, Component.translatable("option.betterxray.highlight_preview")) {
            @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
                g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), color());
            }
            @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
        };
        panel.add(preview);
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
