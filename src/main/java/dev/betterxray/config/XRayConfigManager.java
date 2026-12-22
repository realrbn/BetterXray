package dev.betterxray.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import dev.betterxray.XRayClient;
import dev.betterxray.compat.Platform;
import java.io.IOException;
import java.nio.file.*;

public final class XRayConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Platform.configDir().resolve("betterxray.json");
    private static XRayConfig config = new XRayConfig();
    // Keep protecting the original across later GUI saves and resets until a copy succeeds.
    private static boolean backupRequired;
    private static volatile EspTrackingSnapshot tracking = EspTrackingSnapshot.capture(config);
    public static EspTrackingSnapshot tracking() { return tracking; }
    public static void publishTracking() { tracking = EspTrackingSnapshot.capture(config); }
    public static XRayConfig get() { return config; }

    public static void load() {
        // Written back once the file is created or lacks an entry added later (e.g. "debug"),
        // so every option shows up in the file. Invalid entries are dropped one by one; a file that
        // cannot be read at all is backed up once and replaced by the defaults.
        backupRequired = false;
        boolean write = Files.notExists(FILE);
        if (write) config = new XRayConfig();
        else {
            try (var reader = Files.newBufferedReader(FILE)) {
                JsonObject root = GSON.fromJson(reader, JsonObject.class);
                if (root == null) throw new JsonParseException("empty file");
                // 1.3.2 stored Hide Mobs as a switch; on hid every mob.
                if (root.get("hideMobs") instanceof JsonPrimitive old && old.isBoolean())
                    root.addProperty("hideMobs", (old.getAsBoolean() ? XRayConfig.HideMobs.ALL : XRayConfig.HideMobs.OFF).name());
                boolean[] dropped = {false};
                XRayConfig loaded = parse(root, dropped);
                if (loaded != null) {
                    if (root.has("visibleBlocks") && !root.has("presets")) loaded.migrateLegacyVisibleBlocks(loaded.visibleBlocks);
                    if (!root.has("mobEspGroups")) loaded.migrateLegacyMobEsp();
                    config = loaded;
                    backupRequired = dropped[0];
                    write = backupRequired || !root.has("debug");
                }
            } catch (Exception e) {
                XRayClient.LOGGER.warn("[XRay] Invalid configuration; preserving a backup and using defaults", e);
                config = new XRayConfig();
                backupRequired = true;
                write = true;
            }
        }
        if (write) save();
        else {
            config.sanitize();
            publishTracking();
        }
    }

    /**
     * The config of {@code root}. When a single entry has the wrong type, only that entry falls
     * back to its default ({@code dropped[0]} is set) instead of the whole file.
     */
    private static XRayConfig parse(JsonObject root, boolean[] dropped) {
        try {
            return GSON.fromJson(root, XRayConfig.class);
        } catch (RuntimeException whole) {
            JsonObject kept = new JsonObject();
            for (var entry : root.entrySet()) {
                JsonObject probe = new JsonObject();
                probe.add(entry.getKey(), entry.getValue());
                try {
                    GSON.fromJson(probe, XRayConfig.class);
                    kept.add(entry.getKey(), entry.getValue());
                } catch (RuntimeException invalid) {
                    dropped[0] = true;
                    XRayClient.LOGGER.warn("[XRay] Ignoring invalid config entry \"{}\" ({}); using its default",
                        entry.getKey(), invalid.getMessage());
                }
            }
            return GSON.fromJson(kept, XRayConfig.class);
        }
    }

    /** Copies the current file next to it before it is rewritten; true on success. */
    private static boolean backup() {
        try {
            Files.copy(FILE, FILE.resolveSibling("betterxray.invalid-" + System.currentTimeMillis() + ".json"));
            return true;
        } catch (IOException | SecurityException backupError) {
            XRayClient.LOGGER.warn("[XRay] Could not back up config; skipping save to preserve the original", backupError);
            return false;
        }
    }

    public static void reset() {
        config = new XRayConfig();
        publishTracking();
    }

    public static void save() {
        config.sanitize();
        publishTracking();
        if (backupRequired) {
            if (!Files.notExists(FILE) && !backup()) return;
            backupRequired = false;
        }
        Path tmp = FILE.resolveSibling("betterxray.json.tmp");
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(tmp, GSON.toJson(config));
            try { Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) { XRayClient.LOGGER.error("[XRay] Could not save configuration", e); }
    }
}
