package dev.betterxray.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;

/** Finds ledges open to the End void or a tall Nether cavern. One cache per section compile, never shared across workers. */
final class CaveExposure {
    // Count horizontal steps, so a tall open cliff is treated the same at its top and bottom.
    private static final int EDGE_DISTANCE = 16;
    private final Long2ObjectOpenHashMap<Gap> columns = new Long2ObjectOpenHashMap<>();
    private final ArrayDeque<Gap> queue = new ArrayDeque<>();
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    private int search;
    private final boolean nether;

    CaveExposure(CaveMode mode) {
        nether = mode == CaveMode.NETHER;
    }

    /** A continuous vertical opening. Stacked rooms in one column have separate neighbors. */
    private static final class Gap {
        final int x, z, bottom, top;
        final Gap next;
        final ArrayList<Gap> neighbors = new ArrayList<>(4);
        boolean expanded, hasExit, outside;
        int visited;
        Boolean exposed;

        Gap(int x, int z, int bottom, int top, Gap next) {
            this.x = x;
            this.z = z;
            this.bottom = bottom;
            this.top = top;
            this.next = next;
        }
    }

    boolean exposed(ClientLevel world, BlockPos pos) {
        LevelChunk chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return true;
        Gap start = gap(chunk, pos.getX(), pos.getY(), pos.getZ());
        if (start == null || start.outside) return true;
        if (start.exposed == null) start.exposed = reachesOutside(world, start);
        return start.exposed;
    }

    private boolean reachesOutside(ClientLevel world, Gap start) {
        queue.clear();
        start.visited = ++search;
        queue.add(start);
        for (int step = 0; step < EDGE_DISTANCE && !queue.isEmpty(); step++) {
            for (int left = queue.size(); left > 0; left--) {
                Gap current = queue.removeFirst();
                if (!current.expanded) {
                    current.hasExit = opens(world, current, current.x - 1, current.z)
                        || opens(world, current, current.x + 1, current.z)
                        || opens(world, current, current.x, current.z - 1)
                        || opens(world, current, current.x, current.z + 1);
                    current.expanded = true;
                }
                if (current.hasExit) return true;
                for (Gap neighbor : current.neighbors) {
                    if (neighbor.visited == search) continue;
                    neighbor.visited = search;
                    queue.addLast(neighbor);
                }
            }
        }
        return false;
    }

    /** Only cross a shared air face. Solid partitions and diagonal cracks stop the search. */
    private boolean opens(ClientLevel world, Gap from, int x, int z) {
        LevelChunk chunk = world.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return false;
        for (int y = from.bottom; y <= from.top; y++) {
            Gap other = gap(chunk, x, y, z);
            if (other == null) continue;
            if (other.outside) return true;
            from.neighbors.add(other);
            y = other.top;
        }
        return false;
    }

    private Gap gap(LevelChunk chunk, int x, int y, int z) {
        long key = BlockPos.asLong(x, 0, z);
        Gap first = columns.get(key);
        for (Gap g = first; g != null; g = g.next)
            if (y >= g.bottom && y <= g.top) return g;
        if (!open(chunk, x, y, z)) return null;
        int bottom = y, top = y;
        while (open(chunk, x, bottom - 1, z)) bottom--;
        while (open(chunk, x, top + 1, z)) top++;
        Gap result = new Gap(x, z, bottom, top, first);
        result.outside = (nether && top - bottom + 1 > CaveMode.MAX_NETHER_GAP)
            || chunk.isOutsideBuildHeight(probe.set(x, bottom - 1, z))
            || chunk.isOutsideBuildHeight(probe.set(x, top + 1, z));
        columns.put(key, result);
        return result;
    }

    private boolean open(LevelChunk chunk, int x, int y, int z) {
        probe.set(x, y, z);
        return !chunk.isOutsideBuildHeight(probe) && XRayState.openForCave(chunk, probe, chunk.getBlockState(probe));
    }
}
