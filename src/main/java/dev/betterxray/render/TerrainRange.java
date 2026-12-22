package dev.betterxray.render;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunk;

/** Only the client tick mutates the queue. Workers read one published window per compile. */
final class TerrainRange {
    private static final int MAX_DIRTY = 12;
    private static final long TICK_BUDGET_NS = 600_000;
    // Column -> first section still to visit. A second crossing resets the cursor in place.
    private static final Long2IntLinkedOpenHashMap pending = new Long2IntLinkedOpenHashMap();
    private static volatile TerrainWindow window;
    private static ClientLevel level;
    private static int configured;

    static void configure(int blocks) { configured = blocks; }
    static boolean limited() { return window != null; }

    static boolean contains(int cx, int cz) {
        TerrainWindow current = window;
        return current == null || current.contains(cx, cz);
    }

    static void tick(Minecraft client, boolean rebuilding) {
        var camera = client.getCameraEntity();
        if (camera == null) camera = client.player;
        int radius = client.level != null && camera != null && XRayState.enabled()
            && configured < client.options.getEffectiveRenderDistance() * 16 ? configured : 0;
        TerrainWindow old = window;
        if (rebuilding || level != client.level || radius != (old == null ? 0 : old.radius)) {
            pending.clear();
            level = client.level;
            window = radius == 0 ? null : new TerrainWindow(camera.getBlockX(), camera.getBlockZ(), radius, null);
            if (!rebuilding && level != null && (old != null || window != null)) XRayRenderController.requestRebuild();
            return;
        }
        if (old == null) return;
        int x = camera.getBlockX(), z = camera.getBlockZ();
        if (old.needsMove(x, z)) {
            TerrainWindow next = new TerrainWindow(x, z, radius, old);
            window = next;
            next.difference(old, TerrainRange::enqueue);
            old.difference(next, TerrainRange::enqueue);
        }
        if (pending.isEmpty()) return;
        long start = System.nanoTime();
        int dirty = 0;
        do {
            long key = pending.firstLongKey();
            int cx = SectionPos.x(key), cz = SectionPos.z(key);
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk != null) {
                var sections = chunk.getSections();
                for (int i = pending.get(key); i < sections.length; i++) {
                    if (sections[i].hasOnlyAir()) continue;
                    int cy = chunk.getSectionYFromSectionIndex(i);
                    //? if >=26.1 {
                    client.levelExtractor.setSectionDirty(cx, cy, cz);
                    //?} else {
                    /*client.levelRenderer.setSectionDirty(cx, cy, cz);
                    *///?}
                    if (++dirty >= MAX_DIRTY || System.nanoTime() - start >= TICK_BUDGET_NS) {
                        pending.put(key, i + 1);
                        return;
                    }
                }
            }
            pending.removeFirstInt();
        } while (!pending.isEmpty() && System.nanoTime() - start < TICK_BUDGET_NS);
    }

    private static void enqueue(int x, int z) {
        pending.put(SectionPos.asLong(x, 0, z), 0);
    }
}
