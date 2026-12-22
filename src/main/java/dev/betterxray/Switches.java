package dev.betterxray;

import dev.betterxray.compat.RendererCompatibility;
import dev.betterxray.config.XRayConfig;
import dev.betterxray.config.XRayConfigManager;
import dev.betterxray.render.XRayRenderController;
import dev.betterxray.render.XRayState;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import static dev.betterxray.gui.Labels.onOff;

/**
 * The on/off switches shared by the hotkeys ({@link XRayClient}) and {@code /xray}: each sets
 * the value, applies or saves it and returns the feedback to show.
 */
public final class Switches {
    private Switches() {}

    private static XRayConfig config() { return XRayConfigManager.get(); }

    private static Component message(String key, boolean value) { return Component.translatable(key, onOff(value)); }

    /** Message when Cave-Find cannot run in this dimension, else {@code null}. */
    public static Component caveFindBlocked() {
        return XRayState.caveFindAvailable() ? null : Component.translatable("message.betterxray.cave_find_dimension");
    }

    /** Message when slime chunks cannot be shown (the seed is only known in singleplayer), else {@code null}. */
    public static Component slimeChunksBlocked() {
        return Minecraft.getInstance().getSingleplayerServer() != null ? null
            : Component.translatable("message.betterxray.slime_chunks_singleplayer");
    }

    // ---- switches that change the meshes ----

    public static Component setXRay(boolean value) {
        RendererCompatibility.refresh();
        config().enabled = value;
        XRayRenderController.apply();
        return XRayState.supported() ? message("message.betterxray.xray", XRayState.get().enabled())
            : Component.translatable("message.betterxray.unavailable");
    }

    /** Callers check {@link #caveFindBlocked()} first. */
    public static Component setCaveFind(boolean value) {
        RendererCompatibility.refresh();
        config().caveFind = value;
        XRayRenderController.apply();
        return XRayState.supported() ? message("message.betterxray.cave_find", value)
            : Component.translatable("message.betterxray.unavailable");
    }

    /**
     * Wireframe mode; rebuilds the meshes while the X-Ray view is on (the line opacity is meshed
     * into the terrain). The switch is kept while X-Ray and Cave-Find are off.
     */
    public static Component setWireframe(boolean value) {
        RendererCompatibility.refresh();
        config().wireframe = value;
        XRayRenderController.apply();
        if (value && XRayState.wireframeUnavailable()) return Component.translatable("message.betterxray.wireframe_device");
        if (value && XRayState.faintUnsupported()) return Component.translatable("message.betterxray.wireframe_shader");
        return message("message.betterxray.wireframe", value);
    }

    // ---- saved switches ----

    /** Callers check {@link #slimeChunksBlocked()} first. */
    public static Component setSlimeChunks(boolean value) {
        config().slimeChunkFinderEnabled = value;
        XRayConfigManager.save();
        return message("option.betterxray.slime_chunks", value);
    }

    public static Component setFullbright(boolean value) {
        config().fullbright = value;
        XRayConfigManager.save();
        return message("message.betterxray.fullbright", value);
    }

    public static Component setHighlight(boolean value) {
        config().highlightEnabled = value;
        XRayConfigManager.save();
        return message("message.betterxray.highlight", value);
    }

    public static Component setTracers(boolean value) {
        config().tracersEnabled = value;
        XRayConfigManager.save();
        return message("message.betterxray.tracers", value);
    }

    /** Master switch for mob/player ESP; the per-group and per-mob choices are kept. */
    public static Component setEsp(boolean value) {
        config().mobEspEnabled = value;
        XRayConfigManager.save();
        return message("message.betterxray.esp", value);
    }

    /** Master switch for the ESP tracers; which groups and mobs get one is kept. */
    public static Component setEspTracers(boolean value) {
        config().mobEspTracersEnabled = value;
        XRayConfigManager.save();
        return message("message.betterxray.esp_tracers", value);
    }

    public static Component setEspFullView(boolean value) {
        config().mobEspFullViewDistance = value;
        XRayConfigManager.save();
        return message("message.betterxray.esp_full_view_distance", value);
    }
}
