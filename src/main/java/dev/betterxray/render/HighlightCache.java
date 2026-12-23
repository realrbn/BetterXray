package dev.betterxray.render;

import dev.betterxray.compat.Mc;
import dev.betterxray.config.BlockSelection;
import dev.betterxray.config.XRayConfig;
import dev.betterxray.config.XRayConfigManager;
import dev.betterxray.debug.DebugMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
//?}
//? if >=1.21.11 {
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
//? if >=1.20.5 {
import net.minecraft.world.level.chunk.status.ChunkStatus;
//?} else {
/*import net.minecraft.world.level.chunk.ChunkStatus;
*///?}

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/**
 * Client-thread index of highlighted blocks, per 16³ section. Only sections around the camera
 * are scanned: within the highlight range plus {@link #SCAN_MARGIN}, or every section of the
 * chunks within the render distance when the range follows it. Scans happen on ticks, never in
 * the render pass.
 */
public final class HighlightCache {
    private static ClientLevel world;
    /** Loaded chunks by packed chunk position. */
    private static final Long2ObjectMap<LevelChunk> loaded = new Long2ObjectOpenHashMap<>();
    /** Packed positions of the sections scanned for the current selection; only these are kept up to date. */
    private static final LongSet scanned = new LongOpenHashSet();
    /** Highlighted positions per scanned section that contains any, with the block found there. */
    private static final Long2ObjectMap<Long2ObjectMap<Block>> positions = new Long2ObjectOpenHashMap<>();
    /**
     * Scanned sections left out for exceeding {@link #MAX_PER_SECTION}; block changes there are
     * ignored so a later change does not index part of a section the scan dropped as a whole.
     */
    private static final LongSet dense = new LongOpenHashSet();
    /**
     * Scanned sections with blocks left out for exceeding {@link #MAX_TOTAL}: the whole section, or a
     * block placed later. Scanned again once there is room ({@link #retryOverLimit}).
     */
    private static final LongSet overLimit = new LongOpenHashSet();
    /** Sections still to scan, nearest first. An entry no longer in {@link #queued} was dropped and is skipped. */
    private static final LongArrayFIFOQueue pending = new LongArrayFIFOQueue();
    private static final LongSet queued = new LongOpenHashSet();

    /**
     * Sections are scanned up to this many blocks beyond the highlight range, so veins at its edge
     * stay whole and the camera can move within its section without leaving the indexed area.
     * Indexed sections are dropped only beyond twice the margin, so walking back and forth across
     * the edge does not rescan them.
     */
    private static final double SCAN_MARGIN = 16.0;
    /**
     * At most this many highlighted blocks per section: a section with more (a common block such as
     * stone in the list) is not indexed, which would cost memory and draw time without showing anything useful.
     */
    static final int MAX_PER_SECTION = 512;
    /** At most this many highlighted blocks in total; further sections are not indexed until there is room. */
    static final int MAX_TOTAL = 100_000;
    /** Highlighted blocks currently indexed (sum over {@link #positions}). */
    private static int total;
    /** Scan time per tick; at least one section is scanned. */
    private static final long SCAN_NANOS = 2_000_000L;
    /** Camera position and settings the indexed area was last computed for. */
    private static boolean regionValid;
    private static long regionAnchor;
    private static Vec3 regionEye = Vec3.ZERO;
    private static boolean regionLimited;
    private static int regionView;
    private static double regionRange;
    private static Set<String> configured = Set.of();
    private static Set<Block> blocks = Set.of();
    /** Block a highlighted block counts as within a vein: deepslate ores join their stone variant. */
    private static Map<Block, Block> veinKinds = Map.of();
    private static Map<String, Integer> configuredColors = Map.of();
    private static int tagCheckTicks;
    /** Own highlight colors of selected blocks; every other block uses the global color. */
    private static Map<Block, Integer> blockColors = Map.of();
    private static boolean active;
    private static int lastDrawnBoxes;
    private static int lastDrawnTracers;
    /** Sections scanned and time spent scanning in the last tick; longest scan tick in this world. */
    private static int lastTickSections;
    private static long lastTickNanos;
    private static long maxTickNanos;
    private static int veinRebuilds;
    private static long lastVeinNanos;

    /**
     * Adjacent highlighted blocks of the same kind (sharing a face, edge or corner), drawn as one
     * box and one tracer.
     *
     * @param block        kind of the vein; the stone variant when deepslate ores are mixed in
     * @param bounds       box around all of its blocks
     * @param tracerTarget center of the block closest to the vein's centroid, always inside the vein
     */
    public record Vein(Block block, int count, AABB bounds, Vec3 tracerTarget) {}

    /** Veins of the current index, rebuilt on ticks; empty while vein grouping is off. */
    private static List<Vein> veins = List.of();
    /** Sections of each vein's blocks, parallel to {@link #veins}. */
    private static List<long[]> veinSections = List.of();
    private static boolean veinsDirty;
    /**
     * Sections whose indexed blocks changed since the last vein build. Only veins near them are
     * flooded again ({@link #rebuildVeins()}) unless {@link #veinsFull} asks for every vein.
     */
    private static final LongOpenHashSet dirtySections = new LongOpenHashSet();
    /** The index was cleared or the vein kinds changed: the next build floods everything. */
    private static boolean veinsFull = true;
    private static int ticksSinceVeins;
    /** While sections are still being scanned, veins are rebuilt at most this often. */
    private static final int VEIN_REBUILD_TICKS = 10;
    /**
     * Otherwise at most this often, so mining or placing highlighted blocks in quick succession
     * does not rebuild every tick. A single change after a quiet period rebuilds on the next tick.
     */
    private static final int VEIN_MIN_REBUILD_TICKS = 4;
    /** Set by setting changes (selection, colors, grouping, switch): rebuild on the next tick. */
    private static boolean veinsForced;

    private HighlightCache() {}

    private static long chunkKey(int x, int z) {
        return Mc.pack(new ChunkPos(x, z));
    }

    private static long sectionKey(BlockPos pos) {
        return SectionPos.asLong(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
    }

    /** Lowest / highest section Y of the current world. */
    private static int minSection() { return Mc.minY(world) >> 4; }
    private static int maxSection() { return Mc.maxY(world) >> 4; }

    private static void ensureWorld(ClientLevel level) {
        if (world == level) return;
        world = level;
        loaded.clear();
        clearIndex();
        active = false;
        clearVeins();
        maxTickNanos = 0;
        veinRebuilds = 0;
        lastVeinNanos = 0;
        debugBoxes = List.of();
    }

    /** Forgets every scanned section; the indexed area is computed again on the next tick. */
    private static void clearIndex() {
        scanned.clear();
        positions.clear();
        veinsFull = veinsDirty = true;
        dense.clear();
        overLimit.clear();
        total = 0;
        //? if >=26.3 {
        HighlightMesh.clear();
        meshRegions.clear();
        //?}
        pending.clear();
        queued.clear();
        regionValid = false;
    }

    public static void loaded(ClientLevel level, ChunkPos pos) {
        ensureWorld(level);
        int x = Mc.chunkX(pos), z = Mc.chunkZ(pos);
        LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
        if (chunk == null) return;
        long key = Mc.pack(pos);
        loaded.put(key, chunk);
        // New chunk data replaces whatever was indexed for this column.
        forgetSections(x, z);
        if (!active || !regionValid) return;
        LongArrayList missing = new LongArrayList();
        addMissingSections(x, z, missing);
        long[] sections = nearestFirst(missing);
        ChunkPos camera = new ChunkPos(Mth.floor(regionEye.x) >> 4, Mth.floor(regionEye.z) >> 4);
        if (distanceSquared(key, camera) <= 16) {
            for (int i = sections.length - 1; i >= 0; i--) enqueueFirst(sections[i]);
        } else {
            for (long section : sections) enqueueLast(section);
        }
    }

    public static void unloaded(ClientLevel level, LevelChunk chunk) {
        if (world != level) return;
        ChunkPos pos = chunk.getPos();
        loaded.remove(Mc.pack(pos));
        forgetSections(Mc.chunkX(pos), Mc.chunkZ(pos));
    }

    /**
     * A lower render distance replaces the client's chunk storage and drops the chunks outside it
     * without unloading them: forget those too, or they stay in memory until the world is left.
     */
    private static void forgetDroppedChunks() {
        var source = world.getChunkSource();
        if (loaded.size() <= source.getLoadedChunksCount()) return;
        for (var it = loaded.long2ObjectEntrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            int x = ChunkPos.getX(entry.getLongKey()), z = ChunkPos.getZ(entry.getLongKey());
            if (source.getChunkNow(x, z) == entry.getValue()) continue;
            it.remove();
            forgetSections(x, z);
        }
    }

    /** Drops every section of a chunk column from the index and the scan queue. */
    private static void forgetSections(int chunkX, int chunkZ) {
        for (int y = minSection(), top = maxSection(); y <= top; y++) {
            long section = SectionPos.asLong(chunkX, y, chunkZ);
            scanned.remove(section);
            dense.remove(section);
            overLimit.remove(section);
            queued.remove(section);
            if (removeSection(section)) markVeins(section);
        }
    }

    public static void changed(ClientLevel level, BlockPos pos) {
        if (world != level) return;
        long section = sectionKey(pos);
        // Outside the indexed area, or a pending scan will pick up the change.
        if (!scanned.contains(section) || dense.contains(section)) return;
        Long2ObjectMap<Block> found = positions.get(section);
        // Left out as a whole: the scan that follows once there is room picks up the change.
        if (found == null && overLimit.contains(section)) return;
        long packed = pos.asLong();
        Block block = level.getBlockState(pos).getBlock();
        Block now = blocks.contains(block) ? block : null;
        Block before;
        if (now != null) {
            if (found == null || !found.containsKey(packed)) {
                if (found != null && found.size() >= MAX_PER_SECTION) {
                    // Too many now: left out as a whole, like a scan would.
                    dense.add(section);
                    overLimit.remove(section);
                    removeSection(section);
                    markVeins(section);
                    return;
                }
                if (total >= MAX_TOTAL) { overLimit.add(section); return; }
                total++;
            }
            if (found == null) positions.put(section, found = new Long2ObjectOpenHashMap<>());
            before = found.put(packed, now);
        } else {
            before = found == null ? null : found.remove(packed);
            if (before != null) total--;
            if (found != null && found.isEmpty()) positions.remove(section);
        }
        if (before != now) markVeins(section);
    }

    /** True if the position is currently indexed as highlighted (used by tests). */
    public static boolean isIndexed(BlockPos pos) {
        Long2ObjectMap<Block> found = positions.get(sectionKey(pos));
        return found != null && found.containsKey(pos.asLong());
    }

    /** True if the section containing the position has been scanned (used by tests). */
    public static boolean isScanned(BlockPos pos) {
        return scanned.contains(sectionKey(pos));
    }

    /** Drops the indexed blocks of {@code section}; true when it had any. */
    private static boolean removeSection(long section) {
        var removed = positions.remove(section);
        if (removed == null) return false;
        total -= removed.size();
        return true;
    }

    /** Some highlighted blocks are left out because of the per-section or total limit (debug HUD). */
    public static boolean capped() { return !dense.isEmpty() || !overLimit.isEmpty(); }

    /** Number of client chunks known to the index (used by tests). */
    public static int loadedChunks() { return loaded.size(); }

    /** Number of highlighted positions currently indexed (used by tests). */
    public static int indexedCount() {
        int count = 0;
        for (var found : positions.values()) count += found.size();
        return count;
    }

    /** Veins of the current index (used by tests); empty while vein grouping is off. */
    public static List<Vein> veins() { return veins; }

    /** Boxes / tracers submitted in the last frame (used by tests). */
    public static int lastDrawnBoxes() { return lastDrawnBoxes; }
    public static int lastDrawnTracers() { return lastDrawnTracers; }

    /** Highlight color of a block (opaque ARGB): its own color or the global one. */
    public static int color(Block block) {
        Integer own = blockColors.get(block);
        return own != null ? own : XRayConfigManager.get().highlightColor | 0xff000000;
    }

    private static boolean groupVeins() {
        return XRayConfigManager.get().groupVeins;
    }

    public static void tick(Minecraft client) {
        //? if >=26.3
        HighlightMesh.tick();
        update(client);
        if (!DebugMode.enabled() || client.level == null) {
            debugBoxes = List.of();
            return;
        }
        if (++debugTicks < DEBUG_TICKS) return;
        debugTicks = 0;
        checkInvariants(client);
        debugBoxes = DebugMode.bounds() ? buildDebugBoxes(client) : List.of();
    }

    private static void update(Minecraft client) {
        if (client.level == null) {
            ensureWorld(null);
            return;
        }
        ensureWorld(client.level);
        forgetDroppedChunks();
        // The live config collections are compared every tick and only copied when they changed.
        Set<String> requested = XRayConfigManager.get().highlightBlocks;
        boolean changed = !configured.equals(requested);
        Map<String, Integer> requestedColors = XRayConfigManager.get().highlightBlockColors;
        boolean recolor = false;
        if (++tagCheckTicks >= BlockSelection.TAG_CHECK_TICKS) {
            tagCheckTicks = 0;
            // Selected tags are bound on world join and change on data pack reloads.
            changed |= BlockSelection.hasTags(requested) && !BlockSelection.resolve(requested, null).equals(blocks);
            recolor = BlockSelection.hasTags(requestedColors.keySet()) && !resolveColors(requestedColors).equals(blockColors);
        }
        if (changed || recolor || !configuredColors.equals(requestedColors)) {
            configuredColors = Map.copyOf(requestedColors);
            blockColors = resolveColors(configuredColors);
            if (!changed) {
                // Same selection: only deepslate/stone pairs may have to split or join.
                veinKinds = veinKinds(blocks);
                veinsFull = veinsDirty = true;
                veinsForced = true;
            }
        }
        if (changed) {
            configured = Set.copyOf(requested);
            blocks = Set.copyOf(BlockSelection.resolve(configured, null));
            veinKinds = veinKinds(blocks);
            clearIndex();
            veinsForced = true;
        }
        boolean enabled = XRayConfigManager.get().highlightEnabled && !blocks.isEmpty();
        if (!enabled) {
            active = false;
            clearIndex();
            clearVeins();
            veinsForced = true;
            return;
        }
        updateRegion(client, !active);
        active = true;
        if (pending.isEmpty()) retryOverLimit();
        // Nearest sections first. The time cap protects FPS when a selected block is very common.
        long start = System.nanoTime();
        int scannedNow = 0;
        while (!pending.isEmpty()) {
            long section = pending.dequeueLong();
            if (!queued.remove(section)) continue; // Dropped after it was queued.
            LevelChunk chunk = loaded.get(chunkKey(SectionPos.x(section), SectionPos.z(section)));
            if (chunk != null) {
                scan(section, chunk);
                scannedNow++;
            }
            if (System.nanoTime() - start >= SCAN_NANOS) break;
        }
        lastTickSections = scannedNow;
        lastTickNanos = System.nanoTime() - start;
        maxTickNanos = Math.max(maxTickNanos, lastTickNanos);
        if (!groupVeins()) {
            clearVeins();
            veinsForced = true;
            return;
        }
        if (ticksSinceVeins < VEIN_REBUILD_TICKS) ticksSinceVeins++;
        int interval = pending.isEmpty() ? VEIN_MIN_REBUILD_TICKS : VEIN_REBUILD_TICKS;
        if (veinsDirty && (veinsForced || ticksSinceVeins >= interval)) {
            long veinStart = System.nanoTime();
            if (veinsFull) buildAllVeins();
            else {
                rebuildVeins();
                if (DebugMode.enabled()) checkIncrementalVeins();
            }
            dirtySections.clear();
            veinsFull = false;
            lastVeinNanos = System.nanoTime() - veinStart;
            veinRebuilds++;
            veinsDirty = false;
            veinsForced = false;
            ticksSinceVeins = 0;
            //? if >=26.3
            if (meshVeins) updateMeshVeins();
        }
    }

    /** Highlight colors per block; a block's own color wins over the color of a tag that contains it. */
    private static Map<Block, Integer> resolveColors(Map<String, Integer> colors) {
        Map<Block, Integer> resolved = new HashMap<>();
        for (var entry : colors.entrySet()) {
            if (BlockSelection.isTag(entry.getKey())) continue;
            Block block = Mc.block(entry.getKey());
            if (block != null) resolved.put(block, entry.getValue() | 0xff000000);
        }
        for (var entry : colors.entrySet()) {
            if (!BlockSelection.isTag(entry.getKey())) continue;
            for (Block block : BlockSelection.members(entry.getKey())) resolved.putIfAbsent(block, entry.getValue() | 0xff000000);
        }
        return Map.copyOf(resolved);
    }

    /**
     * Maps {@code ns:deepslate_x} to {@code ns:x} when that block exists and both share a highlight
     * color, every other block to itself.
     */
    private static Map<Block, Block> veinKinds(Set<Block> selected) {
        Map<Block, Block> kinds = new HashMap<>();
        for (Block block : selected) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            Block kind = id.getPath().startsWith("deepslate_")
                ? Mc.block(id.getNamespace() + ":" + id.getPath().substring("deepslate_".length())) : null;
            boolean sameColor = kind != null && Objects.equals(blockColors.get(kind), blockColors.get(block));
            kinds.put(block, sameColor ? kind : block);
        }
        return Map.copyOf(kinds);
    }

    private static Block veinKind(Block block) {
        return veinKinds.getOrDefault(block, block);
    }

    private static void markVeins(long section) {
        veinsDirty = true;
        dirtySections.add(section);
        //? if >=26.3
        if (!meshVeins) HighlightMesh.changed(HighlightMesh.region(section));
    }

    private static void clearVeins() {
        veins = List.of();
        veinSections = List.of();
        dirtySections.clear();
        veinsFull = veinsDirty = true;
    }

    /**
     * Debug mode: the veins built incrementally match a build from scratch (order aside; the tracer
     * target may differ between blocks equally close to the centroid).
     */
    private static void checkIncrementalVeins() {
        record Shape(Block block, int count, AABB bounds) {}
        List<Vein> incremental = veins;
        List<long[]> incrementalSections = veinSections;
        buildAllVeins();
        Map<Shape, Integer> expected = new HashMap<>();
        for (Vein vein : veins) expected.merge(new Shape(vein.block(), vein.count(), vein.bounds()), 1, Integer::sum);
        for (Vein vein : incremental) expected.merge(new Shape(vein.block(), vein.count(), vein.bounds()), -1, Integer::sum);
        expected.values().removeIf(n -> n == 0);
        if (!expected.isEmpty())
            DebugMode.violation("highlight.incremental_veins", expected.size() + " veins differ from a full build ("
                + incremental.size() + " incremental, " + veins.size() + " full)");
        veins = incremental;
        veinSections = incrementalSections;
    }

    /** Every vein from scratch: a flood fill over all indexed positions. */
    private static void buildAllVeins() {
        List<Vein> built = new ArrayList<>();
        List<long[]> sections = new ArrayList<>();
        flood(positions.keySet(), new LongOpenHashSet(indexedCount()), built, sections);
        veins = List.copyOf(built);
        veinSections = sections;
    }

    /**
     * Only the veins the changed sections can affect. A block connects to blocks at most one block
     * away, so a change can only touch veins with a block in a changed section or a neighbor of
     * one. Those veins are flooded again, together with every other vein that shares a section
     * with them (the flood starts from whole sections). Any other vein keeps its blocks and their
     * neighbors, so it stays as it is and the flood never reaches it.
     */
    private static void rebuildVeins() {
        LongOpenHashSet seeds = new LongOpenHashSet();
        for (LongIterator it = dirtySections.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
                seeds.add(SectionPos.offset(section, dx, dy, dz));
        }
        boolean[] dropped = new boolean[veins.size()];
        for (boolean grew = true; grew; ) {
            grew = false;
            for (int i = 0; i < dropped.length; i++) {
                if (dropped[i]) continue;
                long[] sections = veinSections.get(i);
                boolean touches = false;
                for (long section : sections) if (seeds.contains(section)) { touches = true; break; }
                if (!touches) continue;
                dropped[i] = true;
                for (long section : sections) grew |= seeds.add(section);
            }
        }
        List<Vein> built = new ArrayList<>();
        List<long[]> sections = new ArrayList<>();
        for (int i = 0; i < dropped.length; i++) {
            if (dropped[i]) continue;
            built.add(veins.get(i));
            sections.add(veinSections.get(i));
        }
        flood(seeds, new LongOpenHashSet(), built, sections);
        veins = List.copyOf(built);
        veinSections = sections;
    }

    /**
     * Flood fill from every indexed block of the {@code from} sections not visited yet, across
     * chunk borders; neighbors share a face, edge or corner. Adds each vein and its sections.
     */
    private static void flood(LongSet from, LongOpenHashSet visited, List<Vein> out, List<long[]> outSections) {
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongArrayList members = new LongArrayList();
        LongOpenHashSet memberSections = new LongOpenHashSet();
        for (LongIterator sections = from.iterator(); sections.hasNext(); ) {
            Long2ObjectMap<Block> found = positions.get(sections.nextLong());
            if (found == null) continue;
            for (var entry : Long2ObjectMaps.fastIterable(found)) {
                long first = entry.getLongKey();
                if (!visited.add(first)) continue;
                Block kind = veinKind(entry.getValue());
                members.clear();
                memberSections.clear();
                queue.enqueue(first);
                // Neighbors are mostly in the section of the previous lookup: fetch a section's map once.
                long lastSection = Long.MIN_VALUE;
                Long2ObjectMap<Block> lastFound = null;
                while (!queue.isEmpty()) {
                    long packed = queue.dequeueLong();
                    members.add(packed);
                    memberSections.add(SectionPos.blockToSection(packed));
                    for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        long next = BlockPos.offset(packed, dx, dy, dz);
                        long section = SectionPos.blockToSection(next);
                        if (section != lastSection) {
                            lastSection = section;
                            lastFound = positions.get(section);
                        }
                        Block block = lastFound == null ? null : lastFound.get(next);
                        if (block != null && veinKind(block) == kind && visited.add(next)) queue.enqueue(next);
                    }
                }
                out.add(vein(kind, members));
                outSections.add(memberSections.toLongArray());
            }
        }
    }

    private static Vein vein(Block kind, LongArrayList members) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        double sumX = 0, sumY = 0, sumZ = 0;
        int count = members.size();
        for (int i = 0; i < count; i++) {
            long packed = members.getLong(i);
            int x = BlockPos.getX(packed), y = BlockPos.getY(packed), z = BlockPos.getZ(packed);
            minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
            sumX += x; sumY += y; sumZ += z;
        }
        double cx = sumX / count, cy = sumY / count, cz = sumZ / count;
        long closest = members.getLong(0);
        double best = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            long packed = members.getLong(i);
            double dx = BlockPos.getX(packed) - cx, dy = BlockPos.getY(packed) - cy, dz = BlockPos.getZ(packed) - cz;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < best) { best = distance; closest = packed; }
        }
        AABB bounds = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(0.0125);
        return new Vein(kind, count, bounds, Vec3.atCenterOf(BlockPos.of(closest)));
    }

    /**
     * The highlight range for the current render distance: a sphere of {@code range} blocks when
     * {@code limited}, else the {@code view} chunks of the render distance (at least one).
     */
    private record Reach(int view, boolean limited, double range) {
        static Reach current(XRayConfig config) {
            int renderDistance = Minecraft.getInstance().options.renderDistance().get();
            return new Reach(Math.max(1, renderDistance), config.highlightRangeLimited(renderDistance),
                config.getHighlightRangeBlocks(renderDistance));
        }
    }

    private static long distanceSquared(long packed, ChunkPos center) {
        long dx = (long)ChunkPos.getX(packed) - Mc.chunkX(center);
        long dz = (long)ChunkPos.getZ(packed) - Mc.chunkZ(center);
        return dx * dx + dz * dz;
    }

    private static void enqueueFirst(long section) {
        if (queued.add(section)) pending.enqueueFirst(section);
    }

    private static void enqueueLast(long section) {
        if (queued.add(section)) pending.enqueue(section);
    }

    private static Vec3 cameraEye(Minecraft client) {
        Entity camera = client.getCameraEntity();
        if (camera == null) camera = client.player;
        return camera == null ? Vec3.ZERO : camera.getEyePosition();
    }

    /**
     * Recomputes the indexed area when the camera enters another section (another chunk while the
     * range follows the render distance) or the range or render distance changes: drops sections
     * that left it and queues the missing ones, nearest first.
     */
    private static void updateRegion(Minecraft client, boolean force) {
        var config = XRayConfigManager.get();
        Reach reach = Reach.current(config);
        int view = reach.view();
        boolean limited = reach.limited();
        double range = reach.range();
        Vec3 eye = cameraEye(client);
        // Without a range limit whole columns are indexed, so only chunk borders matter.
        long anchor = SectionPos.asLong(Mth.floor(eye.x) >> 4, limited ? Mth.floor(eye.y) >> 4 : 0, Mth.floor(eye.z) >> 4);
        if (!force && regionValid && anchor == regionAnchor && limited == regionLimited
            && view == regionView && range == regionRange) return;
        regionValid = true;
        regionAnchor = anchor;
        regionEye = eye;
        regionLimited = limited;
        regionView = view;
        regionRange = range;
        for (LongIterator it = scanned.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            if (inIndexedArea(section, 1, 2 * SCAN_MARGIN)) continue;
            it.remove();
            dense.remove(section);
            overLimit.remove(section);
            if (removeSection(section)) markVeins(section);
        }
        pending.clear();
        queued.clear();
        LongArrayList missing = new LongArrayList();
        for (LongIterator it = loaded.keySet().iterator(); it.hasNext(); ) {
            long chunk = it.nextLong();
            addMissingSections(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), missing);
        }
        for (long section : nearestFirst(missing)) enqueueLast(section);
    }

    /**
     * True if a section lies within the render distance plus {@code chunkSlack} chunks and, with a
     * range limit, within the range plus {@code margin} blocks of the camera.
     */
    private static boolean inIndexedArea(long section, int chunkSlack, double margin) {
        int cx = Mth.floor(regionEye.x) >> 4, cz = Mth.floor(regionEye.z) >> 4;
        if (Math.abs(SectionPos.x(section) - cx) > regionView + chunkSlack
            || Math.abs(SectionPos.z(section) - cz) > regionView + chunkSlack) return false;
        double reach = regionRange + margin;
        return !regionLimited || sectionDistanceSquared(section) <= reach * reach;
    }

    /** Sections of a chunk column that belong in the index but are neither scanned nor queued. */
    private static void addMissingSections(int chunkX, int chunkZ, LongArrayList out) {
        int bottom = minSection(), top = maxSection();
        if (regionLimited) {
            double reach = regionRange + SCAN_MARGIN;
            bottom = Math.max(bottom, Mth.floor(regionEye.y - reach) >> 4);
            top = Math.min(top, Mth.floor(regionEye.y + reach) >> 4);
        }
        for (int y = bottom; y <= top; y++) {
            long section = SectionPos.asLong(chunkX, y, chunkZ);
            if (!scanned.contains(section) && !queued.contains(section) && inIndexedArea(section, 0, SCAN_MARGIN))
                out.add(section);
        }
    }

    /** Queues the nearest sections left out for {@link #MAX_TOTAL}, only as many as fit for certain, so none is scanned in vain. */
    private static void retryOverLimit() {
        int fitting = (MAX_TOTAL - total) / MAX_PER_SECTION;
        if (fitting == 0 || overLimit.isEmpty()) return;
        long[] sections = nearestFirst(new LongArrayList(overLimit));
        for (int i = 0; i < Math.min(fitting, sections.length); i++) enqueueLast(sections[i]);
    }

    /** Squared distance from the camera the indexed area was computed for to the closest point of a section. */
    private static double sectionDistanceSquared(long section) {
        return sectionDistanceSquared(regionEye, section);
    }

    private static double sectionDistanceSquared(Vec3 eye, long section) {
        double dx = axisDistance(eye.x, SectionPos.x(section));
        double dy = axisDistance(eye.y, SectionPos.y(section));
        double dz = axisDistance(eye.z, SectionPos.z(section));
        return dx * dx + dy * dy + dz * dz;
    }

    private static double axisDistance(double eye, int sectionCoord) {
        double min = sectionCoord * 16.0;
        return Math.max(0.0, Math.max(min - eye, eye - (min + 16.0)));
    }

    private static long[] nearestFirst(LongArrayList sections) {
        long[] sorted = sections.toLongArray();
        LongArrays.quickSort(sorted, (a, b) -> Double.compare(sectionDistanceSquared(a), sectionDistanceSquared(b)));
        return sorted;
    }

    private static void scan(long section, LevelChunk chunk) {
        scanned.add(section);
        Long2ObjectMap<Block> found = null;
        LevelChunkSection[] sections = chunk.getSections();
        int index = SectionPos.y(section) - minSection();
        if (index >= 0 && index < sections.length) {
            LevelChunkSection blockSection = sections[index];
            if (!blockSection.hasOnlyAir() && blockSection.maybeHas(state -> blocks.contains(state.getBlock()))) {
                int baseX = SectionPos.x(section) * 16, baseY = SectionPos.y(section) * 16, baseZ = SectionPos.z(section) * 16;
                cells:
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    Block block = blockSection.getBlockState(x, y, z).getBlock();
                    if (!blocks.contains(block)) continue;
                    if (found == null) found = new Long2ObjectOpenHashMap<>();
                    found.put(BlockPos.asLong(baseX + x, baseY + y, baseZ + z), block);
                    if (found.size() > MAX_PER_SECTION) break cells;
                }
            }
        }
        var previous = positions.get(section);
        int kept = total - (previous == null ? 0 : previous.size());
        boolean tooDense = found != null && found.size() > MAX_PER_SECTION;
        boolean tooMany = !tooDense && found != null && kept + found.size() > MAX_TOTAL;
        if (tooDense) dense.add(section);
        else dense.remove(section);
        if (tooMany) overLimit.add(section);
        else overLimit.remove(section);
        if (tooDense || tooMany) found = null;
        var before = found == null ? positions.remove(section) : positions.put(section, found);
        total = kept + (found == null ? 0 : found.size());
        if (found != null || before != null) markVeins(section);
    }

    /** Receives what one frame draws; the backends differ per Minecraft generation (also used by {@link StructureFinder}). */
    interface Sink {
        void box(AABB box, int color);
        void tracer(Vec3 target, int color);
        /** A line between two world points (debug drawing). */
        void line(Vec3 from, Vec3 to, int color);
    }

    // ---- debug mode ----

    /** Ticks between invariant checks and rebuilds of the drawn scan area. */
    private static final int DEBUG_TICKS = 10;
    /**
     * How far the camera may be from the eye the indexed area was computed for without the area
     * being recomputed: anywhere within the same section, so up to its diagonal.
     */
    private static final double ANCHOR_SLACK = 16.0 * Math.sqrt(3.0);
    private static final int ZONE_RANGE = 0, ZONE_MARGIN = 1, ZONE_OUTSIDE = 2;
    private static final int[] ZONE_COLORS = {0xff40ff40, 0xffffd040, 0xffff3030};
    private static final int RANGE_COLOR = 0xff40e0ff, REACH_COLOR = 0xff4060ff;
    /** Sections waiting for their scan, and the ESP range. */
    private static final int QUEUED_COLOR = 0xffffffff, ESP_RANGE_COLOR = 0xffff8020;
    /** Most section boxes drawn in {@link DebugMode#sections()} mode (nearest first) and of queued ones. */
    private static final int MAX_DEBUG_SECTIONS = 4096, MAX_DEBUG_QUEUED = 1024;
    private static int debugTicks;

    /** A drawn piece of the index: a chunk column, a single section or a queued section. */
    private record DebugBox(AABB box, int color) {}

    private static volatile List<DebugBox> debugBoxes = List.of();

    /**
     * Index state for {@code /betterxray debug stats} and tests.
     *
     * @param farthestScanned distance from the camera to the closest point of the farthest scanned section
     * @param farthestAllowed farthest distance a scanned section may have with a range limit
     *                        (range, scan margin and keep zone), or -1 when the render distance limits
     * @param outsideSections scanned sections outside every area the index may cover (always 0 unless broken)
     * @param veinRebuilds    veins built since the world was joined
     */
    public record Stats(boolean active, boolean limited, double range, int viewChunks, int scannedSections,
                        int queuedSections, int sectionsWithHits, int indexedPositions, int veins,
                        double farthestScanned, double farthestAllowed, int outsideSections, int lastTickSections,
                        long lastTickNanos, long maxTickNanos, int veinRebuilds, long lastVeinNanos,
                        int drawnBoxes, int drawnTracers) {}

    public static Stats stats(Minecraft client) {
        var config = XRayConfigManager.get();
        Reach reach = Reach.current(config);
        Vec3 eye = cameraEye(client);
        double farthest = 0;
        int outside = 0;
        for (LongIterator it = scanned.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            farthest = Math.max(farthest, sectionDistanceSquared(eye, section));
            if (zone(section, eye, reach) == ZONE_OUTSIDE) outside++;
        }
        return new Stats(active, reach.limited(), reach.range(), reach.view(), scanned.size(), queued.size(), positions.size(), indexedCount(),
            veins.size(), Math.sqrt(farthest), reach.limited() ? reach.range() + 2 * SCAN_MARGIN + ANCHOR_SLACK : -1, outside,
            lastTickSections, lastTickNanos, maxTickNanos, veinRebuilds, lastVeinNanos, lastDrawnBoxes, lastDrawnTracers);
    }

    /**
     * Where a section lies for a camera at {@code eye}, measured independently of the cached
     * indexed area: within the highlight range, within the scan margin or the zone where indexed
     * sections are kept, or outside every area the index may cover.
     */
    private static int zone(long section, Vec3 eye, Reach reach) {
        int cx = Mth.floor(eye.x) >> 4, cz = Mth.floor(eye.z) >> 4;
        int chunks = Math.max(Math.abs(SectionPos.x(section) - cx), Math.abs(SectionPos.z(section) - cz));
        // Kept sections may be one chunk beyond the render distance (see updateRegion).
        if (chunks > reach.view() + 1) return ZONE_OUTSIDE;
        int inside = chunks > reach.view() ? ZONE_MARGIN : ZONE_RANGE;
        if (!reach.limited()) return inside;
        double distance = Math.sqrt(sectionDistanceSquared(eye, section));
        if (distance <= reach.range()) return inside;
        return distance <= reach.range() + 2 * SCAN_MARGIN + ANCHOR_SLACK ? ZONE_MARGIN : ZONE_OUTSIDE;
    }

    private static String describe(long section, Vec3 eye) {
        return "section " + SectionPos.x(section) + "," + SectionPos.y(section) + "," + SectionPos.z(section)
            + " at " + Math.round(Math.sqrt(sectionDistanceSquared(eye, section))) + " blocks";
    }

    /**
     * Checks the index against the current camera and settings. Every check recomputes what it
     * expects from the configuration instead of trusting the cached region, so a stale or wrong
     * region shows up as a violation.
     */
    private static void checkInvariants(Minecraft client) {
        var config = XRayConfigManager.get();
        Reach reach = Reach.current(config);
        Vec3 eye = cameraEye(client);
        String setting = " (range " + (reach.limited() ? Math.round(reach.range()) + " blocks" : "render distance")
            + ", view " + reach.view() + " chunks)";
        if (!active) {
            if (!scanned.isEmpty() || !positions.isEmpty() || !queued.isEmpty())
                DebugMode.violation("highlight.index_while_off", scanned.size() + " scanned, " + queued.size()
                    + " queued sections while highlighting is off");
            return;
        }
        for (LongIterator it = scanned.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            if (zone(section, eye, reach) != ZONE_OUTSIDE) continue;
            DebugMode.violation("highlight.scan_outside_range", "scanned " + describe(section, eye) + setting);
            break;
        }
        for (LongIterator it = queued.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            if (zone(section, eye, reach) != ZONE_OUTSIDE) continue;
            DebugMode.violation("highlight.queue_outside_range", "queued " + describe(section, eye) + setting);
            break;
        }
        for (var entry : Long2ObjectMaps.fastIterable(positions)) {
            long section = entry.getLongKey();
            if (!scanned.contains(section)) {
                DebugMode.violation("highlight.positions_not_scanned", "positions kept for unscanned " + describe(section, eye));
                break;
            }
            for (var found : Long2ObjectMaps.fastIterable(entry.getValue())) {
                BlockPos pos = BlockPos.of(found.getLongKey());
                if (sectionKey(pos) != section)
                    DebugMode.violation("highlight.position_wrong_section", pos.toShortString() + " filed under " + describe(section, eye));
                else if (!blocks.contains(found.getValue()))
                    DebugMode.violation("highlight.unselected_block", BuiltInRegistries.BLOCK.getKey(found.getValue())
                        + " at " + pos.toShortString() + " is indexed but not selected");
            }
        }
        if (!groupVeins() && !veins.isEmpty())
            DebugMode.violation("highlight.veins_while_ungrouped", veins.size() + " veins while Group Veins is off");
    }

    /**
     * The drawn index: per chunk column a box from its lowest to its highest scanned section,
     * colored by the farthest {@link #zone} among them, plus every section outside all allowed
     * areas on its own. In {@link DebugMode#sections()} mode every scanned section gets its own
     * box instead (the nearest {@value #MAX_DEBUG_SECTIONS}). Queued sections are drawn white.
     */
    private static List<DebugBox> buildDebugBoxes(Minecraft client) {
        var config = XRayConfigManager.get();
        Reach reach = Reach.current(config);
        Vec3 eye = cameraEye(client);
        List<DebugBox> result = new ArrayList<>();
        if (DebugMode.sections()) {
            LongArrayList sorted = new LongArrayList(scanned);
            sorted.sort((long a, long b) -> Double.compare(sectionDistanceSquared(eye, a), sectionDistanceSquared(eye, b)));
            for (int i = 0; i < Math.min(sorted.size(), MAX_DEBUG_SECTIONS); i++) {
                long section = sorted.getLong(i);
                result.add(new DebugBox(sectionBox(section, 0.5), ZONE_COLORS[zone(section, eye, reach)]));
            }
        } else {
            // Per column: lowest section, highest section, zone.
            Long2ObjectOpenHashMap<int[]> columns = new Long2ObjectOpenHashMap<>();
            for (LongIterator it = scanned.iterator(); it.hasNext(); ) {
                long section = it.nextLong();
                int y = SectionPos.y(section), zone = zone(section, eye, reach);
                if (zone == ZONE_OUTSIDE) result.add(new DebugBox(sectionBox(section, 0.5), ZONE_COLORS[ZONE_OUTSIDE]));
                int[] column = columns.computeIfAbsent(chunkKey(SectionPos.x(section), SectionPos.z(section)), k -> new int[] {y, y, zone});
                column[0] = Math.min(column[0], y);
                column[1] = Math.max(column[1], y);
                column[2] = Math.max(column[2], zone);
            }
            for (var entry : Long2ObjectMaps.fastIterable(columns)) {
                double x = ChunkPos.getX(entry.getLongKey()) * 16.0, z = ChunkPos.getZ(entry.getLongKey()) * 16.0;
                int[] column = entry.getValue();
                AABB box = new AABB(x, column[0] * 16.0, z, x + 16, column[1] * 16.0 + 16, z + 16).inflate(-0.25);
                result.add(new DebugBox(box, ZONE_COLORS[column[2]]));
            }
        }
        int queuedBoxes = 0;
        for (LongIterator it = queued.iterator(); it.hasNext() && queuedBoxes < MAX_DEBUG_QUEUED; queuedBoxes++)
            result.add(new DebugBox(sectionBox(it.nextLong(), 2.0), QUEUED_COLOR));
        return List.copyOf(result);
    }

    /** Box of a section, shrunk by {@code inset} on every side so neighbors stay apart. */
    private static AABB sectionBox(long section, double inset) {
        double x = SectionPos.x(section) * 16.0, y = SectionPos.y(section) * 16.0, z = SectionPos.z(section) * 16.0;
        return new AABB(x, y, z, x + 16, y + 16, z + 16).inflate(-inset);
    }

    /**
     * Debug drawing: the index (see {@link #buildDebugBoxes}: green within the range, yellow in
     * the scan margin, red outside every allowed area, white queued), the highlight range as a
     * wireframe sphere with the scan reach as a second hull (or, without a range limit, the
     * render distance as squares), the ESP range and the Structure Finder's scan area.
     */
    private static void drawDebug(Vec3 eye, Frustum frustum, Sink sink) {
        if (!DebugMode.bounds() || Minecraft.getInstance().level == null) return;
        for (DebugBox box : debugBoxes) if (frustum.isVisible(box.box())) sink.box(box.box(), box.color());
        Minecraft client = Minecraft.getInstance();
        var config = XRayConfigManager.get();
        if (config.highlightEnabled) {
            Reach reach = Reach.current(config);
            if (reach.limited()) {
                sphere(sink, eye, reach.range(), 5, RANGE_COLOR);
                sphere(sink, eye, reach.range() + SCAN_MARGIN, 1, REACH_COLOR);
            } else {
                chunkSquare(sink, eye, reach.view(), RANGE_COLOR);
                chunkSquare(sink, eye, reach.view() + 1, REACH_COLOR);
            }
        }
        if (config.mobEspEnabled && config.mobEspRangeBlocks > 0) {
            Entity camera = client.getCameraEntity();
            if (camera != null) sphere(sink, camera.getEyePosition(), config.mobEspRangeBlocks, 1, ESP_RANGE_COLOR);
        }
        StructureFinder.drawDebug(frustum, sink);
    }

    /**
     * Wireframe sphere: {@code rings} circles of latitude spread evenly between the poles (an odd
     * count includes the equator) and {@code rings + 1} great circles through the poles.
     */
    private static void sphere(Sink sink, Vec3 center, double radius, int rings, int color) {
        final int segments = 72;
        for (int ring = 0; ring < rings; ring++) {
            double latitude = Math.PI * (ring + 1) / (rings + 1) - Math.PI / 2;
            double y = Math.sin(latitude) * radius, r = Math.cos(latitude) * radius;
            Vec3 previous = null;
            for (int i = 0; i <= segments; i++) {
                double angle = i * 2 * Math.PI / segments;
                Vec3 point = center.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
                if (previous != null) sink.line(previous, point, color);
                previous = point;
            }
        }
        int meridians = rings + 1;
        for (int meridian = 0; meridian < meridians; meridian++) {
            double longitude = meridian * Math.PI / meridians, dx = Math.cos(longitude), dz = Math.sin(longitude);
            Vec3 previous = null;
            for (int i = 0; i <= segments; i++) {
                double angle = i * 2 * Math.PI / segments, a = Math.cos(angle) * radius;
                Vec3 point = center.add(dx * a, Math.sin(angle) * radius, dz * a);
                if (previous != null) sink.line(previous, point, color);
                previous = point;
            }
        }
    }

    /** Horizontal square at eye height around the chunks up to {@code chunks} away from the camera's chunk. */
    private static void chunkSquare(Sink sink, Vec3 eye, int chunks, int color) {
        int cx = Mth.floor(eye.x) >> 4, cz = Mth.floor(eye.z) >> 4;
        double minX = (cx - chunks) * 16.0, maxX = (cx + chunks + 1) * 16.0;
        double minZ = (cz - chunks) * 16.0, maxZ = (cz + chunks + 1) * 16.0, y = eye.y;
        sink.line(new Vec3(minX, y, minZ), new Vec3(maxX, y, minZ), color);
        sink.line(new Vec3(maxX, y, minZ), new Vec3(maxX, y, maxZ), color);
        sink.line(new Vec3(maxX, y, maxZ), new Vec3(minX, y, maxZ), color);
        sink.line(new Vec3(minX, y, maxZ), new Vec3(minX, y, minZ), color);
    }

    /**
     * Wraps a sink so every drawn box is checked against the highlight range: with a range limit,
     * its closest point must lie within the range.
     */
    private static Sink checkedSink(Sink sink, Vec3 eye) {
        Reach reach = Reach.current(XRayConfigManager.get());
        if (!reach.limited()) return sink;
        double range = reach.range();
        return new Sink() {
            @Override public void box(AABB box, int color) {
                double dx = Math.max(0.0, Math.max(box.minX - eye.x, eye.x - box.maxX));
                double dy = Math.max(0.0, Math.max(box.minY - eye.y, eye.y - box.maxY));
                double dz = Math.max(0.0, Math.max(box.minZ - eye.z, eye.z - box.maxZ));
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (distance > range + 0.05)
                    DebugMode.violation("highlight.drawn_outside_range", "box at " + BlockPos.containing(box.getCenter()).toShortString()
                        + " drawn " + Math.round(distance) + " blocks away, range " + Math.round(range));
                sink.box(box, color);
            }
            @Override public void tracer(Vec3 target, int color) { sink.tracer(target, color); }
            @Override public void line(Vec3 from, Vec3 to, int color) { sink.line(from, to, color); }
        };
    }

    /**
     * Walks the index for one frame. A range below the render distance is a sphere around the
     * camera; boxes and tracers share it.
     */
    private static void visit(Vec3 eye, Frustum frustum, boolean tracers, Sink sink) {
        if (DebugMode.enabled()) sink = checkedSink(sink, eye);
        if (groupVeins()) {
            visitVeins(eye, frustum, tracers, sink);
            return;
        }
        Minecraft client = Minecraft.getInstance();
        var config = XRayConfigManager.get();
        Reach reach = Reach.current(config);
        int view = reach.view();
        boolean limited = reach.limited();
        double range = reach.range();
        double rangeSquared = range * range;
        int cx = Mth.floor(eye.x) >> 4, cz = Mth.floor(eye.z) >> 4;
        int boxes = 0, lines = 0;
        //? if >=26.3
        boxes = prepareMesh(eye, frustum, view, limited ? range : Double.POSITIVE_INFINITY);
        // Objects are only created for what is drawn: this runs for every indexed block each frame.
        for (var entry : Long2ObjectMaps.fastIterable(positions)) {
            long section = entry.getLongKey();
            int sx = SectionPos.x(section), sz = SectionPos.z(section);
            if (Math.abs(sx - cx) > view || Math.abs(sz - cz) > view || !world.getChunkSource().hasChunk(sx, sz)) continue;
            double minX = sx * 16.0, minY = SectionPos.y(section) * 16.0, minZ = sz * 16.0;
            // Per-block range checks are only needed for sections that cross the range sphere.
            boolean checkBlocks = false;
            if (limited) {
                double nearX = Math.max(0.0, Math.max(minX - eye.x, eye.x - (minX + 16)));
                double nearY = Math.max(0.0, Math.max(minY - eye.y, eye.y - (minY + 16)));
                double nearZ = Math.max(0.0, Math.max(minZ - eye.z, eye.z - (minZ + 16)));
                if (nearX * nearX + nearY * nearY + nearZ * nearZ > rangeSquared) continue;
                double farX = Math.max(Math.abs(minX - eye.x), Math.abs(minX + 16 - eye.x));
                double farY = Math.max(Math.abs(minY - eye.y), Math.abs(minY + 16 - eye.y));
                double farZ = Math.max(Math.abs(minZ - eye.z), Math.abs(minZ + 16 - eye.z));
                checkBlocks = farX * farX + farY * farY + farZ * farZ > rangeSquared;
            }
            boolean inMesh = false;
            //? if >=26.3
            inMesh = HighlightMesh.covers(HighlightMesh.region(section));
            boolean visibleSection = !inMesh
                && frustum.isVisible(new AABB(minX, minY, minZ, minX + 16, minY + 16, minZ + 16).inflate(0.0125));
            if (!visibleSection && !tracers) continue;
            for (var found : Long2ObjectMaps.fastIterable(entry.getValue())) {
                long packed = found.getLongKey();
                int x = BlockPos.getX(packed), y = BlockPos.getY(packed), z = BlockPos.getZ(packed);
                if (checkBlocks) {
                    double dx = x + 0.5 - eye.x, dy = y + 0.5 - eye.y, dz = z + 0.5 - eye.z;
                    if (dx * dx + dy * dy + dz * dz > rangeSquared) continue;
                }
                AABB box = null;
                if (visibleSection) {
                    box = blockBox(x, y, z);
                    if (!frustum.isVisible(box)) box = null;
                }
                if (box == null && !tracers) continue;
                int color = color(found.getValue());
                if (box != null) {
                    sink.box(box, color);
                    boxes++;
                }
                if (tracers) {
                    sink.tracer(new Vec3(x + 0.5, y + 0.5, z + 0.5), color);
                    lines++;
                }
            }
        }
        lastDrawnBoxes = boxes;
        lastDrawnTracers = lines;
    }

    /** Like {@link #visit} with one box and tracer per vein. */
    private static void visitVeins(Vec3 eye, Frustum frustum, boolean tracers, Sink sink) {
        Minecraft client = Minecraft.getInstance();
        var config = XRayConfigManager.get();
        Reach reach = Reach.current(config);
        int view = reach.view();
        boolean limited = reach.limited();
        double range = reach.range();
        double rangeSquared = range * range;
        int cx = Mth.floor(eye.x) >> 4, cz = Mth.floor(eye.z) >> 4;
        int boxes = 0, lines = 0;
        //? if >=26.3
        boxes = prepareMesh(eye, frustum, view, limited ? range : Double.POSITIVE_INFINITY);
        for (Vein vein : veins) {
            Vec3 target = vein.tracerTarget();
            int vx = Mth.floor(target.x) >> 4, vz = Mth.floor(target.z) >> 4;
            if (Math.abs(vx - cx) > view || Math.abs(vz - cz) > view || !world.getChunkSource().hasChunk(vx, vz)) continue;
            // In range when the closest point of the vein is.
            AABB bounds = vein.bounds();
            if (limited) {
                double dx = Math.max(0.0, Math.max(bounds.minX - eye.x, eye.x - bounds.maxX));
                double dy = Math.max(0.0, Math.max(bounds.minY - eye.y, eye.y - bounds.maxY));
                double dz = Math.max(0.0, Math.max(bounds.minZ - eye.z, eye.z - bounds.maxZ));
                if (dx * dx + dy * dy + dz * dz > rangeSquared) continue;
            }
            boolean inMesh = false;
            //? if >=26.3
            inMesh = HighlightMesh.covers(meshRegion(vein));
            if (inMesh && !tracers) continue;
            int color = color(vein.block());
            if (!inMesh && frustum.isVisible(bounds)) {
                sink.box(bounds, color);
                boxes++;
            }
            if (tracers) {
                sink.tracer(target, color);
                lines++;
            }
        }
        lastDrawnBoxes = boxes;
        lastDrawnTracers = lines;
    }

    //? if >=26.3 {
    /** What the buffers of {@link HighlightMesh} show: veins or single blocks, in which colors. */
    private static boolean meshVeins;
    private static int meshColor;
    private static Map<Block, Integer> meshBlockColors = Map.of();
    /** Veins per mesh region, by their tracer target; only kept while veins are drawn. */
    private static Long2ObjectMap<List<Vein>> meshRegions = new Long2ObjectOpenHashMap<>();

    private static long meshRegion(Vein vein) {
        Vec3 target = vein.tracerTarget();
        return HighlightMesh.region(Mth.floor(target.x) >> 4, Mth.floor(target.y) >> 4, Mth.floor(target.z) >> 4);
    }

    /** Marks the regions whose veins differ since the last call. */
    private static void updateMeshVeins() {
        Long2ObjectMap<List<Vein>> before = meshRegions;
        meshRegions = new Long2ObjectOpenHashMap<>();
        for (Vein vein : veins) meshRegions.computeIfAbsent(meshRegion(vein), key -> new ArrayList<>()).add(vein);
        for (var entry : meshRegions.long2ObjectEntrySet())
            if (!entry.getValue().equals(before.get(entry.getLongKey()))) HighlightMesh.changed(entry.getLongKey());
        for (long key : before.keySet()) if (!meshRegions.containsKey(key)) HighlightMesh.changed(key);
    }

    /** Starts over when the drawn settings changed, then lets the mesh choose what it draws in this frame. */
    private static int prepareMesh(Vec3 eye, Frustum frustum, int view, double range) {
        boolean grouped = groupVeins();
        int global = XRayConfigManager.get().highlightColor;
        if (grouped != meshVeins || global != meshColor || blockColors != meshBlockColors) {
            meshVeins = grouped;
            meshColor = global;
            meshBlockColors = blockColors;
            meshRegions = new Long2ObjectOpenHashMap<>();
            HighlightMesh.clear();
            if (grouped) updateMeshVeins();
            else for (long section : positions.keySet()) HighlightMesh.changed(HighlightMesh.region(section));
        }
        return HighlightMesh.prepare(eye, frustum, view, range, grouped ? HighlightCache::meshVeins : HighlightCache::meshBlocks);
    }

    private static void meshVeins(long region, HighlightMesh.Output out) {
        for (Vein vein : meshRegions.getOrDefault(region, List.of())) {
            Vec3 target = vein.tracerTarget();
            out.box(vein.bounds(), color(vein.block()), Mth.floor(target.x) >> 4, Mth.floor(target.z) >> 4);
        }
    }

    private static void meshBlocks(long region, HighlightMesh.Output out) {
        HighlightMesh.forEachSection(region, section -> {
            var found = positions.get(section);
            if (found == null) return;
            int sx = SectionPos.x(section), sz = SectionPos.z(section);
            for (var entry : Long2ObjectMaps.fastIterable(found)) {
                long packed = entry.getLongKey();
                out.box(blockBox(BlockPos.getX(packed), BlockPos.getY(packed), BlockPos.getZ(packed)), color(entry.getValue()), sx, sz);
            }
        });
    }
    //?}

    /** A little larger than the block, so its edges are not hidden in the block's own faces. */
    private static AABB blockBox(int x, int y, int z) {
        return new AABB(x - 0.0125, y - 0.0125, z - 0.0125, x + 1.0125, y + 1.0125, z + 1.0125);
    }

    private static boolean shouldRender() {
        var config = XRayConfigManager.get();
        if (!config.highlightEnabled || world == null || positions.isEmpty()
            || Minecraft.getInstance().level != world) {
            lastDrawnBoxes = 0;
            lastDrawnTracers = 0;
            return false;
        }
        return true;
    }

    //? if >=1.21.11 {
    static final float BOX_STROKE = 2.5f;

    /** Always-on-top gizmo backend; the caller opens the per-frame gizmo collection. */
    static Sink gizmoSink(Vec3 tracerStart) {
        // One stroke style per color in this frame; usually only a handful of colors.
        var styles = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<GizmoStyle>();
        return new Sink() {
            @Override public void box(AABB box, int color) {
                Gizmos.cuboid(box, styles.computeIfAbsent(color, c -> GizmoStyle.stroke(c, BOX_STROKE))).setAlwaysOnTop();
            }
            @Override public void tracer(Vec3 target, int color) { Gizmos.line(tracerStart, target, color, 1.5f).setAlwaysOnTop(); }
            @Override public void line(Vec3 from, Vec3 to, int color) { Gizmos.line(from, to, color, 1.5f).setAlwaysOnTop(); }
        };
    }

    private static void gizmos(Vec3 eye, Frustum frustum, Vec3 tracerStart) {
        visit(eye, frustum, XRayConfigManager.get().tracersEnabled, gizmoSink(tracerStart));
    }

    //?}

    //? if >=26.1 {
    public static void render(CameraRenderState camera) {
        //? if >=26.3
        HighlightMesh.beginFrame();
        drawDebug(camera.pos, camera.cullFrustum, gizmoSink(camera.pos));
        if (!shouldRender()) return;
        var config = XRayConfigManager.get();
        Vec3 tracerStart = config.tracersEnabled ? tracerStart(camera, Minecraft.getInstance()) : camera.pos;
        gizmos(camera.pos, camera.cullFrustum, tracerStart);
    }

    /**
     * Tracers start this far ahead on the view axis; drawn always-on-top, the point still sits on the
     * crosshair. Shader packs (Iris) project lines with a slightly different camera than vanilla, and
     * close to the eye that difference became a large angle: at 0.25 blocks the start jumped 30 px
     * with the view bobbing. At 16 blocks it stays within 2 px.
     */
    private static final float TRACER_START_DISTANCE = 16f;

    /** Shared with the ESP tracers ({@link MobEspRenderer}). */
    static Vec3 tracerStart(CameraRenderState camera, Minecraft client) {
        // Gizmo lines starting at the eye are clipped. Invert the same view effects
        // that Minecraft applies to its projection so the start stays
        // at the screen center even while the player's view is bobbing.
        Matrix4f viewEffects = new Matrix4f();
        var entity = camera.entityRenderState;
        if (entity.isLiving) {
            if (entity.isDeadOrDying) {
                float duration = Math.min(entity.deathTime, 20.0f);
                viewEffects.rotateZ((float) Math.toRadians(40.0f - 8000.0f / (duration + 200.0f)));
            }
            if (entity.hurtTime >= 0.0f) {
                float hurt = entity.hurtTime / entity.hurtDuration;
                hurt = Mth.sin(hurt * hurt * hurt * hurt * (float) Math.PI);
                float yaw = (float) Math.toRadians(entity.hurtDir);
                float tilt = (float) Math.toRadians(-hurt * 14.0f * client.options.damageTiltStrength().get());
                viewEffects.rotateY(-yaw).rotateZ(tilt).rotateY(yaw);
            }
        }
        if (client.options.bobView().get() && entity.isPlayer) {
            float phase = entity.backwardsInterpolatedWalkDistance * (float) Math.PI;
            float bob = entity.bob;
            viewEffects.translate(Mth.sin(phase) * bob * 0.5f, -Math.abs(Mth.cos(phase) * bob), 0.0f);
            viewEffects.rotateZ((float) Math.toRadians(Mth.sin(phase) * bob * 3.0f));
            viewEffects.rotateX((float) Math.toRadians(Math.abs(Mth.cos(phase - 0.2f) * bob) * 5.0f));
        }
        Vector3f offset = viewEffects.mul(new Matrix4f(camera.viewRotationMatrix)).invert()
            .transformPosition(0.0f, 0.0f, -TRACER_START_DISTANCE, new Vector3f());
        return camera.pos.add(offset.x(), offset.y(), offset.z());
    }
    //?} else if >=1.21.11 {
    /*/// @param tracerStart world point at the screen center just in front of the camera
    public static void render(Vec3 eye, Frustum frustum, Vec3 tracerStart) {
        drawDebug(eye, frustum, gizmoSink(tracerStart));
        if (!shouldRender()) return;
        gizmos(eye, frustum, tracerStart);
    }
    *///?} else {
    /*/// Draws with always-on-top line render types; vertices are camera-relative.
    public static void render(Vec3 eye, Frustum frustum, Vec3 tracerStart, PoseStack.Pose pose) {
        var sink = new LineSink(eye, tracerStart, pose);
        drawDebug(eye, frustum, sink);
        if (shouldRender()) visit(eye, frustum, XRayConfigManager.get().tracersEnabled, sink);
        sink.finish();
    }

    /^*
     * Line backend: boxes are written while visiting, tracers are collected and written by
     * {@link #finish} (the immediate buffer source holds one render type at a time).
     ^/
    static final class LineSink implements Sink {
        private final Vec3 eye;
        private final Vec3 tracerStart;
        private final PoseStack.Pose pose;
        private final MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        private final List<Vec3> lineStarts = new ArrayList<>();
        private final List<Vec3> lineEnds = new ArrayList<>();
        private final it.unimi.dsi.fastutil.ints.IntArrayList lineColors = new it.unimi.dsi.fastutil.ints.IntArrayList();
        private VertexConsumer boxes;

        LineSink(Vec3 eye, Vec3 tracerStart, PoseStack.Pose pose) {
            this.eye = eye;
            this.tracerStart = tracerStart;
            this.pose = pose;
        }

        @Override public void box(AABB box, int color) {
            if (boxes == null) boxes = buffers.getBuffer(XRayRenderTypes.HIGHLIGHT_BOXES);
            LineBuffers.box(boxes, pose, box.move(-eye.x, -eye.y, -eye.z), red(color), green(color), blue(color), 1f);
        }

        @Override public void tracer(Vec3 target, int color) { line(tracerStart, target, color); }

        @Override public void line(Vec3 from, Vec3 to, int color) {
            lineStarts.add(from);
            lineEnds.add(to);
            lineColors.add(color);
        }

        void finish() {
            if (boxes != null) buffers.endBatch(XRayRenderTypes.HIGHLIGHT_BOXES);
            if (lineStarts.isEmpty()) return;
            VertexConsumer lines = buffers.getBuffer(XRayRenderTypes.TRACERS);
            for (int i = 0; i < lineStarts.size(); i++) {
                int color = lineColors.getInt(i);
                LineBuffers.line(lines, pose, lineStarts.get(i).subtract(eye), lineEnds.get(i).subtract(eye),
                    red(color), green(color), blue(color), 1f);
            }
            buffers.endBatch(XRayRenderTypes.TRACERS);
        }
    }

    private static float red(int color) { return (color >> 16 & 255) / 255f; }
    private static float green(int color) { return (color >> 8 & 255) / 255f; }
    private static float blue(int color) { return (color & 255) / 255f; }
    *///?}
}
