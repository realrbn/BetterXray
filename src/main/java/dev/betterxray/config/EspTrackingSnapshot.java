package dev.betterxray.config;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Only the selection and range cross the integrated-server thread boundary. */
public record EspTrackingSnapshot(boolean active, int range, Set<MobEspGroup> groups,
                                  Map<String, Boolean> entities, Map<String, Boolean> items) {
    private static final EspTrackingSnapshot OFF = new EspTrackingSnapshot(false, 0, Set.of(), Map.of(), Map.of());

    public EspTrackingSnapshot {
        groups = Set.copyOf(groups);
        entities = Map.copyOf(entities);
        items = Map.copyOf(items);
    }

    public static EspTrackingSnapshot capture(XRayConfig config) {
        if (!config.mobEspEnabled || !config.mobEspFullViewDistance) return OFF;
        var groups = EnumSet.noneOf(MobEspGroup.class);
        for (var group : MobEspGroup.values()) if (config.groupEsp(group).enabled()) groups.add(group);
        return new EspTrackingSnapshot(true, config.mobEspRangeBlocks, groups,
            overrides(config.mobEsp), overrides(config.itemEsp));
    }

    private static Map<String, Boolean> overrides(Map<String, XRayConfig.MobEspSettings> settings) {
        var result = new HashMap<String, Boolean>();
        settings.forEach((id, entry) -> {
            if (entry.enabled != null) result.put(id, entry.enabled);
        });
        return result;
    }

    public boolean entityEnabled(String id, MobEspGroup group) {
        return entities.getOrDefault(id, groups.contains(group));
    }

    public boolean itemEnabled(String id) {
        return items.getOrDefault(id, entityEnabled(XRayConfig.ITEM_ENTITY, MobEspGroup.OBJECTS));
    }
}
