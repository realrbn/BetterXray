package dev.betterxray.config;

import dev.betterxray.compat.Mc;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

public final class XRayConfig {
    public static final int PRESET_COUNT = 3;
    public static final int MAX_PRESET_NAME_LENGTH = 32;

    public boolean enabled = false;
    /**
     * Cave-Find (hotkey U, 26.x): block faces next to underground air stay opaque, the rest of the
     * terrain follows {@link #terrainOpacity}. Shows the X-Ray view on its own, also with X-Ray off.
     */
    public boolean caveFind = false;
    /**
     * Which mobs are not drawn while X-Ray or Cave-Find is on: none, only those behind blocks, or
     * all of them. Mobs with active ESP stay visible.
     */
    public HideMobs hideMobs = HideMobs.OFF;
    public boolean fullbright = false;
    public float terrainOpacity = 0.15f;
    /**
     * Wireframe mode: while X-Ray or Cave-Find is on, the unselected terrain is drawn
     * as lines instead of faint faces. Preset blocks and Cave-Find faces stay filled.
     */
    public boolean wireframe = false;
    /** Opacity of the Wireframe lines; replaces {@link #terrainOpacity} for the terrain while the mode is on. */
    public float wireframeOpacity = 1.0f;
    public boolean showWater = true;
    public boolean showLava = true;
    /** Experimental (Fabric 26.3+, Iris): faint terrain under separateAo shader packs via a shader patch. */
    public boolean shaderOpacityPatch = false;
    /** Checks once per session, in the first singleplayer world, whether a newer version is listed. */
    public boolean updateCheckEnabled = true;
    /**
     * Unlocks the developer commands {@code /betterxray debug ...}. Off: they are neither
     * suggested nor run. Only set in the file; configs without the entry get {@code false}.
     */
    public boolean debug = false;
    public boolean highlightEnabled = false;
    public boolean tracersEnabled = false;
    /**
     * Adjacent highlighted blocks of the same kind form a vein with one box and one tracer; off
     * draws every block on its own.
     */
    public boolean groupVeins = true;
    /** Global highlight color; blocks without an entry in {@link #highlightBlockColors} use it. */
    public int highlightColor = 0xffff00ff;
    /** Per-block highlight colors, keyed by block registry ID; overrides {@link #highlightColor}. */
    public Map<String, Integer> highlightBlockColors = new LinkedHashMap<>();
    public static final int XRAY_STEP_BLOCKS = 16;
    /** Horizontal terrain radius in blocks, zero follows render distance. */
    public int xrayRangeBlocks = 0;
    /** Smallest selectable highlight/ESP range and slider step, in blocks. */
    public static final int RANGE_STEP_BLOCKS = 8;
    /** Largest finite ESP and terrain range in blocks. */
    public static final int MAX_RANGE_BLOCKS = 512;

    /** Highlight and tracer range in blocks around the camera; zero follows the render distance. */
    public int highlightRangeBlocks = 0;
    /** Read only while migrating the 1.0.0–1.0.6 chunk-based highlight range. */
    public Integer highlightRangeChunks;
    public Set<String> highlightBlocks = new LinkedHashSet<>();
    public boolean slimeChunkFinderEnabled = false;
    /** Structure Finder (singleplayer): boxes around the selected structures. */
    public boolean structureFinderEnabled = false;
    public boolean structureTracersEnabled = false;
    /** Structures the finder shows, keyed by structure registry ID (worldgen, read from the integrated server). */
    public Set<String> structures = new LinkedHashSet<>();
    /** Own box/tracer colors of structure groups, keyed by group key; groups without one keep their generated color. */
    public Map<String, Integer> structureColors = new LinkedHashMap<>();
    /**
     * Per-mob ESP overrides, keyed by entity registry ID. Independent of X-Ray and block
     * highlighting. A {@code null} field inherits the value of the mob's {@link MobEspGroup}.
     */
    public Map<String, MobEspSettings> mobEsp = new LinkedHashMap<>();
    /**
     * Per-item ESP overrides for dropped items, keyed by item registry ID. A
     * {@code null} field follows the dropped-item entity ({@link #ITEM_ENTITY}) and through it
     * the Objects group, just as a mob follows its group.
     */
    public Map<String, MobEspSettings> itemEsp = new LinkedHashMap<>();
    /** Entity type of dropped items; its ESP settings are the defaults of every item. */
    public static final String ITEM_ENTITY = "minecraft:item";
    /** Master switch for all mob/player ESP (hotkey J); group and mob settings stay untouched. */
    public boolean mobEspEnabled = true;
    /**
     * Master switch for the tracers of ESP targets (hotkey K, 26.x); which groups and mobs get one
     * is kept in their settings. Independent of the block-highlight tracers ({@link #tracersEnabled}).
     */
    public boolean mobEspTracersEnabled = true;
    /** Player ESP: show the player's name above the head (replaces the vanilla name tag). */
    public boolean playerEspName = true;
    /** Player ESP: how the player's health is shown above the head. */
    public HealthDisplay playerEspHealth = HealthDisplay.BAR;
    /** ESP range in blocks around the camera for all groups and mobs; zero means unlimited. */
    public int mobEspRangeBlocks = 0;
    /**
     * Singleplayer: ESP targets are sent to the client up to the view distance instead of their
     * entity tracking range (monsters 128 blocks), so they stay rendered as far as terrain is.
     */
    public boolean mobEspFullViewDistance = false;
    /** ESP defaults per {@link MobEspGroup}, keyed by {@link MobEspGroup#id}. */
    public Map<String, MobEspGroupSettings> mobEspGroups = createDefaultEspGroups();
    public int activePreset = 0;
    public List<XRayPreset> presets = createDefaultPresets();

    /** Read only while migrating the pre-preset configuration format. */
    public Set<String> visibleBlocks;

    public static XRayPreset createDefaultPreset(int index) {
        return switch (index) {
            case 0 -> new XRayPreset("Preset 1", defaultPreset1Blocks());
            case 1 -> new XRayPreset("Preset 2", new LinkedHashSet<>());
            case 2 -> new XRayPreset("Preset 3", new LinkedHashSet<>());
            default -> throw new IllegalArgumentException("Invalid preset index: " + index);
        };
    }

    public static List<XRayPreset> createDefaultPresets() {
        List<XRayPreset> result = new ArrayList<>(PRESET_COUNT);
        for (int i = 0; i < PRESET_COUNT; i++) result.add(createDefaultPreset(i));
        return result;
    }

    public static Set<String> defaultPreset1Blocks() {
        Set<String> ids = new LinkedHashSet<>();
        for (String ore : new String[]{"coal", "iron", "copper", "gold", "redstone", "lapis", "diamond", "emerald"}) {
            ids.add("minecraft:" + ore + "_ore");
            ids.add("minecraft:deepslate_" + ore + "_ore");
        }
        for (String block : new String[]{
            "nether_gold_ore", "nether_quartz_ore", "ancient_debris", "chest", "trapped_chest",
            "ender_chest", "barrel", "spawner",
            //? if >=1.20.5
            "trial_spawner", "vault"
        }) ids.add("minecraft:" + block);
        return ids;
    }

    public static Map<String, MobEspGroupSettings> createDefaultEspGroups() {
        Map<String, MobEspGroupSettings> groups = new LinkedHashMap<>();
        for (MobEspGroup group : MobEspGroup.values()) groups.put(group.id, new MobEspGroupSettings(group));
        return groups;
    }

    public MobEspGroupSettings espGroup(MobEspGroup group) {
        if (mobEspGroups == null) mobEspGroups = createDefaultEspGroups();
        return mobEspGroups.computeIfAbsent(group.id, ignored -> new MobEspGroupSettings(group));
    }

    /**
     * Client-only lookup without inserting defaults. The integrated server uses EspTrackingSnapshot.
     * After {@link #sanitize()} every group exists; the fallback only covers a config not sanitized yet.
     */
    private MobEspGroupSettings readEspGroup(MobEspGroup group) {
        Map<String, MobEspGroupSettings> groups = mobEspGroups;
        MobEspGroupSettings settings = groups == null ? null : groups.get(group.id);
        return settings != null ? settings : new MobEspGroupSettings(group);
    }

    /**
     * ESP settings after inheritance, also while switched off (the GUI shows them): each field comes
     * from the first level that sets it. Mobs: own override, then group. Items: own override, then
     * the dropped-item entity's override, then the Objects group.
     */
    public record EffectiveEsp(boolean enabled, EspStyle style, int color, boolean tracer) {
        /** The settings to render with, or {@code null} when off. */
        public ResolvedEsp resolved() { return enabled ? new ResolvedEsp(style, color, tracer) : null; }
    }

    private static EffectiveEsp cascade(MobEspSettings own, MobEspSettings parent, MobEspGroupSettings group) {
        Boolean enabled = own == null ? null : own.enabled;
        EspStyle style = own == null ? null : own.style;
        Integer color = own == null ? null : own.color;
        Boolean tracer = own == null ? null : own.tracer;
        if (parent != null) {
            if (enabled == null) enabled = parent.enabled;
            if (style == null) style = parent.style;
            if (color == null) color = parent.color;
            if (tracer == null) tracer = parent.tracer;
        }
        if (style == null) style = group.style;
        return new EffectiveEsp(enabled == null ? group.enabled : enabled, style == null ? EspStyle.OUTLINE : style,
            (color == null ? group.color : color) | 0xff000000, tracer == null ? group.tracer : tracer);
    }

    /** One override entry, read only (see {@link #readEspGroup}). */
    private static MobEspSettings readOverride(Map<String, MobEspSettings> overrides, String id) {
        return overrides == null ? null : overrides.get(id);
    }

    /** A group's own settings. */
    public EffectiveEsp groupEsp(MobEspGroup group) { return cascade(null, null, readEspGroup(group)); }

    /** A mob's settings: its own overrides on top of its group. */
    public EffectiveEsp effectiveEsp(String entityId, MobEspGroup group) {
        return cascade(readOverride(mobEsp, entityId), null, readEspGroup(group));
    }

    /** A dropped item's settings: its own overrides on top of the dropped-item entity. */
    public EffectiveEsp effectiveItemEsp(String itemId) {
        return cascade(readOverride(itemEsp, itemId), readOverride(mobEsp, ITEM_ENTITY), readEspGroup(MobEspGroup.OBJECTS));
    }

    /** What a mob's overrides fall back to (its group), or an item's (the dropped-item entity). */
    public EffectiveEsp inheritedEsp(MobEspGroup group, boolean item) {
        return item ? effectiveEsp(ITEM_ENTITY, MobEspGroup.OBJECTS) : groupEsp(group);
    }

    /**
     * Switches a mob's or item's ESP; the override is only kept while it differs from what it
     * inherits, and an override entry left empty is removed.
     */
    public void setEspEnabled(String id, MobEspGroup group, boolean item, boolean enabled) {
        Map<String, MobEspSettings> overrides = item ? itemEsp : mobEsp;
        var own = overrides.computeIfAbsent(id, ignored -> new MobEspSettings());
        own.enabled = enabled == inheritedEsp(group, item).enabled() ? null : enabled;
        if (own.isEmpty()) overrides.remove(id);
    }

    /** Effective ESP of one mob, or {@code null} when off. */
    public ResolvedEsp resolveEsp(String entityId, MobEspGroup group) { return effectiveEsp(entityId, group).resolved(); }

    /** Effective ESP of a dropped item, or {@code null} when off. */
    public ResolvedEsp resolveItemEsp(String itemId) { return effectiveItemEsp(itemId).resolved(); }

    public boolean espEnabled(String entityId, MobEspGroup group) { return effectiveEsp(entityId, group).enabled(); }
    public EspStyle espStyle(String entityId, MobEspGroup group) { return effectiveEsp(entityId, group).style(); }
    public boolean espTracer(String entityId, MobEspGroup group) { return effectiveEsp(entityId, group).tracer(); }
    public int espColor(String entityId, MobEspGroup group) { return effectiveEsp(entityId, group).color(); }

    public boolean itemEspEnabled(String itemId) { return effectiveItemEsp(itemId).enabled(); }
    public EspStyle itemEspStyle(String itemId) { return effectiveItemEsp(itemId).style(); }
    public boolean itemEspTracer(String itemId) { return effectiveItemEsp(itemId).tracer(); }
    public int itemEspColor(String itemId) { return effectiveItemEsp(itemId).color(); }

    /** Removes every per-mob override of the given group's mobs; returns how many mobs changed. */
    public int clearEspOverrides(Predicate<String> inGroup) {
        int before = mobEsp.size();
        mobEsp.entrySet().removeIf(entry -> inGroup.test(entry.getKey()));
        return before - mobEsp.size();
    }

    /**
     * Converts the first 1.0.6 development format, where every mob entry carried a mandatory
     * enabled flag, style and color and there were no groups. Enabled mobs keep all three values
     * as overrides; disabled mobs now follow their group and only keep a non-default look.
     */
    public void migrateLegacyMobEsp() {
        mobEspGroups = createDefaultEspGroups();
        if (mobEsp == null) return;
        mobEsp.values().removeIf(Objects::isNull);
        for (MobEspSettings setting : mobEsp.values()) {
            if (Boolean.TRUE.equals(setting.enabled)) {
                if (setting.style == null) setting.style = EspStyle.OUTLINE;
                if (setting.color == null) setting.color = LEGACY_ESP_COLOR;
                continue;
            }
            setting.enabled = null;
            if (setting.style == EspStyle.OUTLINE && (setting.color == null || (setting.color | 0xff000000) == LEGACY_ESP_COLOR)) {
                setting.style = null;
                setting.color = null;
            }
        }
        mobEsp.values().removeIf(MobEspSettings::isEmpty);
    }

    /** Effective highlight color of one block: its own color, otherwise the global one. */
    public int highlightColor(String blockId) {
        Integer own = highlightBlockColors.get(blockId);
        return (own != null ? own : highlightColor) | 0xff000000;
    }

    public XRayPreset getActivePreset() {
        if (activePreset < 0 || activePreset >= PRESET_COUNT) activePreset = 0;
        return presets.get(activePreset);
    }

    public Set<String> getActiveVisibleBlocks() { return getActivePreset().visibleBlocks; }

    /** Effective highlight range in blocks: the configured value, capped at the render distance. */
    public int getHighlightRangeBlocks(int renderDistance) {
        int maximum = Math.max(1, renderDistance) * 16;
        return highlightRangeBlocks == 0 ? maximum : Mc.clamp(highlightRangeBlocks, 1, maximum);
    }

    /** True when the configured highlight range is smaller than the render distance. */
    public boolean highlightRangeLimited(int renderDistance) {
        return highlightRangeBlocks > 0 && highlightRangeBlocks < Math.max(1, renderDistance) * 16;
    }

    /** True when an ESP target at this squared distance from the camera is within the ESP range. */
    public boolean inEspRange(double distanceSquared) {
        return mobEspRangeBlocks <= 0 || distanceSquared <= (double)mobEspRangeBlocks * mobEspRangeBlocks;
    }

    public boolean setActivePreset(int index) {
        int valid = index >= 0 && index < PRESET_COUNT ? index : 0;
        if (activePreset == valid) return false;
        activePreset = valid;
        return true;
    }

    public int cycleActivePreset() {
        activePreset = activePreset < 0 || activePreset >= PRESET_COUNT ? 0 : (activePreset + 1) % PRESET_COUNT;
        return activePreset;
    }

    public void resetPreset(int index) {
        if (index < 0 || index >= PRESET_COUNT) index = 0;
        presets.set(index, createDefaultPreset(index));
    }

    public void migrateLegacyVisibleBlocks(Set<String> legacyBlocks) {
        presets = createDefaultPresets();
        presets.set(0, new XRayPreset("Preset 1", legacyBlocks == null ? defaultPreset1Blocks() : new LinkedHashSet<>(legacyBlocks)));
        activePreset = 0;
        visibleBlocks = null;
    }

    /** Trimmed, control characters removed, at most {@link #MAX_PRESET_NAME_LENGTH}; null when empty. */
    public static String sanitizePresetName(String raw) {
        StringBuilder clean = new StringBuilder();
        raw.codePoints().filter(c -> !Character.isISOControl(c)).forEach(clean::appendCodePoint);
        String name = clean.toString().trim();
        if (name.isEmpty()) return null;
        if (name.length() > MAX_PRESET_NAME_LENGTH) {
            int end = MAX_PRESET_NAME_LENGTH;
            if (Character.isHighSurrogate(name.charAt(end - 1))) end--;
            name = name.substring(0, end).trim();
        }
        return name;
    }

    public void sanitize() {
        mobEsp = sanitizeOverrides(mobEsp);
        itemEsp = sanitizeOverrides(itemEsp);
        if (mobEspGroups == null) mobEspGroups = new LinkedHashMap<>();
        Map<String, MobEspGroupSettings> groups = new LinkedHashMap<>();
        for (MobEspGroup group : MobEspGroup.values()) {
            MobEspGroupSettings setting = mobEspGroups.get(group.id);
            if (setting == null) setting = new MobEspGroupSettings(group);
            setting.sanitize();
            groups.put(group.id, setting);
        }
        mobEspGroups = groups;
        if (highlightBlocks == null) highlightBlocks = new LinkedHashSet<>();
        highlightBlocks.remove(null);
        if (structures == null) structures = new LinkedHashSet<>();
        structures.remove(null);
        structureColors = sanitizeColors(structureColors);
        if (hideMobs == null) hideMobs = HideMobs.OFF;
        highlightColor |= 0xff000000;
        highlightBlockColors = sanitizeColors(highlightBlockColors);
        if (highlightRangeChunks != null) {
            // 1.0.6 and older stored whole chunks; keep the same reach in blocks.
            if (highlightRangeChunks > 0 && highlightRangeBlocks == 0)
                highlightRangeBlocks = Math.min(highlightRangeChunks, MAX_RANGE_BLOCKS / 16) * 16;
            highlightRangeChunks = null;
        }
        if (playerEspHealth == null) playerEspHealth = HealthDisplay.BAR;
        xrayRangeBlocks = xrayRangeBlocks <= 0 ? 0 : XRAY_STEP_BLOCKS *
            Mc.clamp(Math.round(xrayRangeBlocks / (float)XRAY_STEP_BLOCKS), 1, MAX_RANGE_BLOCKS / XRAY_STEP_BLOCKS);
        highlightRangeBlocks = sanitizeRange(highlightRangeBlocks);
        mobEspRangeBlocks = sanitizeRange(mobEspRangeBlocks);
        if (!Float.isFinite(terrainOpacity)) terrainOpacity = 0.15f;
        terrainOpacity = Mc.clamp(terrainOpacity, 0.0f, 0.80f);
        if (!Float.isFinite(wireframeOpacity)) wireframeOpacity = 1.0f;
        wireframeOpacity = Mc.clamp(wireframeOpacity, 0.10f, 1.0f);
        if (activePreset < 0 || activePreset >= PRESET_COUNT) activePreset = 0;

        List<XRayPreset> repaired = new ArrayList<>(PRESET_COUNT);
        for (int i = 0; i < PRESET_COUNT; i++) {
            XRayPreset preset = presets != null && i < presets.size() ? presets.get(i) : null;
            if (preset == null) preset = createDefaultPreset(i);
            preset.sanitize(i);
            repaired.add(preset);
        }
        presets = repaired;
        visibleBlocks = null;
    }

    /** Drops null and empty override entries and makes the colors opaque. */
    private static Map<String, MobEspSettings> sanitizeOverrides(Map<String, MobEspSettings> overrides) {
        if (overrides == null) return new LinkedHashMap<>();
        overrides.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        overrides.values().forEach(MobEspSettings::sanitize);
        overrides.values().removeIf(MobEspSettings::isEmpty);
        return overrides;
    }

    /** Drops null entries and makes the colors opaque. */
    private static Map<String, Integer> sanitizeColors(Map<String, Integer> colors) {
        if (colors == null) return new LinkedHashMap<>();
        colors.entrySet().removeIf(entry -> entry.getKey() == null || entry.getValue() == null);
        colors.replaceAll((key, color) -> color | 0xff000000);
        return colors;
    }

    /** Zero (render distance / unlimited) or a range between one step and the maximum. */
    private static int sanitizeRange(int blocks) {
        return blocks <= 0 ? 0 : Mc.clamp(blocks, RANGE_STEP_BLOCKS, MAX_RANGE_BLOCKS);
    }

    public enum EspStyle { OUTLINE, BOX }

    /** Hide Mobs: off, only mobs without line of sight from the camera (behind walls), or all mobs. */
    public enum HideMobs {
        OFF, WALLS, ALL;
        public HideMobs next() { return values()[(ordinal() + 1) % values().length]; }
        public String key() { return "option.betterxray.hide_mobs." + name().toLowerCase(Locale.ROOT); }
    }

    /** Player ESP health display: off, numbers, bar or both. */
    public enum HealthDisplay {
        OFF, NUMBERS, BAR, BOTH;
        public boolean numbers() { return this == NUMBERS || this == BOTH; }
        public boolean bar() { return this == BAR || this == BOTH; }
        public HealthDisplay next() { return values()[(ordinal() + 1) % values().length]; }
    }

    /** Color every mob entry had before ESP groups existed. */
    public static final int LEGACY_ESP_COLOR = 0xff00ffff;

    /** {@code tracer}: a line from the screen center to the target, in the ESP color. */
    public record ResolvedEsp(EspStyle style, int color, boolean tracer) {}

    /** Per-mob overrides; every {@code null} field follows the mob's group. */
    public static final class MobEspSettings {
        public Boolean enabled;
        public EspStyle style;
        public Integer color;
        public Boolean tracer;

        public boolean isEmpty() { return enabled == null && style == null && color == null && tracer == null; }

        public void sanitize() {
            if (color != null) color |= 0xff000000;
        }
    }

    public static final class MobEspGroupSettings {
        public boolean enabled = false;
        public EspStyle style = EspStyle.OUTLINE;
        public int color;
        public boolean tracer = false;

        public MobEspGroupSettings() { color = MobEspGroup.OTHER.defaultColor; }
        public MobEspGroupSettings(MobEspGroup group) { color = group.defaultColor; style = group.defaultStyle; }

        public void sanitize() {
            if (style == null) style = EspStyle.OUTLINE;
            color |= 0xff000000;
        }
    }

    public static final class XRayPreset {
        public String name;
        public Set<String> visibleBlocks;

        public XRayPreset() {}
        public XRayPreset(String name, Set<String> visibleBlocks) {
            this.name = name;
            this.visibleBlocks = visibleBlocks;
        }

        private void sanitize(int index) {
            String clean = name == null ? null : sanitizePresetName(name);
            name = clean != null ? clean : "Preset " + (index + 1);
            if (visibleBlocks == null) visibleBlocks = createDefaultPreset(index).visibleBlocks;
            else visibleBlocks.remove(null);
        }
    }
}
