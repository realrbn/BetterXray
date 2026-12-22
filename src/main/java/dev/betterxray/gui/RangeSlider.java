package dev.betterxray.gui;

import dev.betterxray.compat.Mc;
import dev.betterxray.config.XRayConfig;
import dev.betterxray.config.XRayConfigManager;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
//? if >=1.21.11 {
//?} else {
/*import org.lwjgl.glfw.GLFW;
*///?}
import java.util.function.IntConsumer;

/**
 * Range slider in blocks. The positions are one step apart; the last
 * position stands for zero, the special "no own limit" value (render distance or unlimited).
 */
final class RangeSlider extends AbstractSliderButton {
    private final int finiteSteps, stepSize;
    private final String key;
    private final Component special;
    private final IntConsumer apply;

    /**
     * @param finiteSteps number of finite positions: step, 2·step, … finiteSteps·step blocks
     * @param key         translation key with one argument, the block count
     * @param special     label argument shown at the last position (stored as zero)
     */
    private RangeSlider(int stepSize, int finiteSteps, int current, String key, Component special, IntConsumer apply) {
        super(0, 0, 0, GuiLayout.BUTTON_HEIGHT, Component.empty(), position(current, finiteSteps, stepSize));
        this.stepSize = stepSize;
        this.finiteSteps = finiteSteps;
        this.key = key;
        this.special = special;
        this.apply = apply;
        updateMessage();
    }

    private static double position(int blocks, int finiteSteps, int stepSize) {
        if (blocks <= 0) return 1.0;
        int step = Mc.clamp(Math.round(blocks / (float)stepSize), 1, finiteSteps);
        return (step - 1.0) / finiteSteps;
    }

    /** Selected range in blocks, or zero for the special last position. */
    int selectedBlocks() {
        int step = (int)Math.round(value * finiteSteps);
        return step >= finiteSteps ? 0 : (step + 1) * stepSize;
    }

    @Override protected void updateMessage() {
        int blocks = selectedBlocks();
        setMessage(Component.translatable(key, blocks == 0 ? special
            : Component.translatable("option.betterxray.range_blocks", blocks)));
    }

    //? if >=1.21.11 {
    //?} else {
    /*/^*
     * Arrow keys move one range step at a time. Minecraft 1.21.1 moves sliders by one
     * pixel per key press, which would need dozens of presses to change a discrete range.
     ^/
    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        double before = value;
        boolean handled = super.keyPressed(key, scanCode, modifiers);
        boolean arrow = key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT;
        if (handled && arrow && value != before) {
            int step = (int)Math.round(before * finiteSteps) + (key == GLFW.GLFW_KEY_RIGHT ? 1 : -1);
            value = Mc.clamp(step, 0, finiteSteps) / (double)finiteSteps;
            applyValue();
            updateMessage();
        }
        return handled;
    }

    *///?}
    /** Updates the config only; the screen saves it once when it is removed, not per drag event. */
    @Override protected void applyValue() {
        apply.accept(selectedBlocks());
    }

    static RangeSlider xray() {
        var config = XRayConfigManager.get();
        return new RangeSlider(XRayConfig.XRAY_STEP_BLOCKS, XRayConfig.MAX_RANGE_BLOCKS / XRayConfig.XRAY_STEP_BLOCKS,
            config.xrayRangeBlocks, "option.betterxray.xray_range", Component.translatable("command.betterxray.render_distance"),
            blocks -> config.xrayRangeBlocks = blocks);
    }

    /** Highlight range from 8 blocks up to just below the render distance, then "Render Distance". */
    static RangeSlider highlight(int renderDistance) {
        var config = XRayConfigManager.get();
        int maximum = Math.max(1, renderDistance) * 16;
        int steps = Math.max(1, maximum / XRayConfig.RANGE_STEP_BLOCKS - 1);
        int current = config.highlightRangeLimited(renderDistance) ? config.highlightRangeBlocks : 0;
        return new RangeSlider(XRayConfig.RANGE_STEP_BLOCKS, steps, current, "option.betterxray.range",
            Component.translatable("option.betterxray.range_render_distance", maximum),
            blocks -> config.highlightRangeBlocks = blocks);
    }

    /** ESP range from 8 to 512 blocks, then "Unlimited". */
    static RangeSlider esp() {
        var config = XRayConfigManager.get();
        return new RangeSlider(XRayConfig.RANGE_STEP_BLOCKS, XRayConfig.MAX_RANGE_BLOCKS / XRayConfig.RANGE_STEP_BLOCKS, config.mobEspRangeBlocks,
            "option.betterxray.esp_range", Component.translatable("option.betterxray.range_unlimited"),
            blocks -> {
                config.mobEspRangeBlocks = blocks;
                XRayConfigManager.publishTracking();
            });
    }
}
