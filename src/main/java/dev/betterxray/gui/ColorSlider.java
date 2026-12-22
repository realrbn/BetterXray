package dev.betterxray.gui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Slider of one RGB channel (0 = red, 1 = green, 2 = blue) of a color. */
final class ColorSlider extends AbstractSliderButton {
    private final int channel;
    private final IntSupplier color;
    private final IntConsumer changed;

    /** {@code changed} receives the current color with this channel replaced. */
    ColorSlider(int width, int channel, IntSupplier color, IntConsumer changed) {
        super(0, 0, width, GuiLayout.BUTTON_HEIGHT, Component.empty(), ((color.getAsInt() >>> (16 - 8 * channel)) & 255) / 255.0);
        this.channel = channel;
        this.color = color;
        this.changed = changed;
        updateMessage();
    }

    @Override protected void updateMessage() {
        setMessage(Component.translatable("option.betterxray.color." + channel, (int)Math.round(value * 255)));
    }

    @Override protected void applyValue() {
        int shift = 16 - 8 * channel;
        changed.accept((color.getAsInt() & ~(255 << shift)) | ((int)Math.round(value * 255) << shift));
    }
}
