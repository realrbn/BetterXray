package dev.betterxray.gui;

import net.minecraft.network.chat.Component;

/** Labels and the preset color cycle shared by the screens and commands. */
public final class Labels {
    private Labels() {}

    /** Color button cycle (ESP and highlight colors), with the names in {@link #colorName}. */
    static final int[] COLORS = {0xff00ffff, 0xffff5555, 0xff55ff55, 0xff5555ff,
        0xffffff55, 0xffff55ff, 0xffffaa00, 0xffffffff, 0xffaaaaaa, 0xff000000};
    private static final String[] COLOR_NAMES = {"cyan", "red", "green", "blue", "yellow", "magenta", "orange", "white", "gray", "black"};

    /** Vanilla "ON" / "OFF". */
    public static Component onOff(boolean value) {
        return Component.translatable(value ? "options.on" : "options.off");
    }

    /** A button label with an on/off value, such as "Fullbright: ON". */
    public static Component state(String key, boolean value) {
        return Component.translatable(key, onOff(value));
    }

    /** The color after {@code current} in the cycle; the first one for a custom color. */
    static int nextColor(int current) {
        int index = -1;
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == current) index = i;
        return COLORS[(index + 1) % COLORS.length];
    }

    /** The name of a preset color, else its hex code. */
    static Component colorName(int color) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == (color | 0xff000000))
            return Component.translatable("color.betterxray." + COLOR_NAMES[i]);
        return Component.literal(String.format("#%06X", color & 0xffffff));
    }
}
