package dev.betterxray.render;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Six-connected path lengths through dark space, independent of the renderer. */
record CaveRegion(BlockPos anchor, LongOpenHashSet space) {
    static final int SOLID = 0, EDGE = 1, PASSABLE = 2;
    private static final int ENTER = 8, KEEP = 14, RECENTER = 3;
    private static final Direction[] DIRECTIONS = Direction.values();

    interface Cells {
        int at(long key);
    }

    static CaveRegion update(Cells cells, BlockPos eye, BlockPos anchor, LongOpenHashSet previous) {
        if (cells.at(eye.asLong()) != PASSABLE) {
            eye = eye.below();
            if (cells.at(eye.asLong()) != PASSABLE) return new CaveRegion(null, new LongOpenHashSet());
        }
        boolean continuing = previous.contains(eye.asLong());
        if (!continuing || anchor == null || anchor.distSqr(eye) >= RECENTER * RECENTER
            || cells.at(anchor.asLong()) != PASSABLE) anchor = eye;
        LongOpenHashSet next = flood(cells, anchor, continuing ? previous : null);
        // A new wall or a short teleport can separate the eye from an otherwise valid anchor.
        if (!next.contains(eye.asLong())) return new CaveRegion(eye, flood(cells, eye, null));
        return new CaveRegion(anchor, next);
    }

    private static LongOpenHashSet flood(Cells cells, BlockPos start, LongOpenHashSet previous) {
        LongOpenHashSet result = new LongOpenHashSet();
        LongOpenHashSet visited = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        visited.add(start.asLong());
        result.add(start.asLong());
        queue.enqueue(start.asLong());
        // Even in open air the 14-step octahedron contains only 4089 cells.
        for (int step = 1; step <= KEEP && !queue.isEmpty(); step++) {
            for (int left = queue.size(); left > 0; left--) {
                long current = queue.dequeueLong();
                for (Direction direction : DIRECTIONS) {
                    long neighbor = BlockPos.offset(current, direction);
                    boolean known = previous != null && previous.contains(neighbor);
                    if (!known && step > ENTER) continue;
                    if (visited.contains(neighbor)) continue;
                    // Grow one layer per update outside the immediate surroundings. An alternate
                    // route can still reach this cell, so rejected edges must not mark it visited.
                    if (!known && step > RECENTER) {
                        if (previous != null && !previous.contains(current)) continue;
                        if (opensIntoRoom(cells, current, neighbor, direction)) continue;
                    }
                    visited.add(neighbor);
                    int kind = cells.at(neighbor);
                    if (kind == SOLID) continue;
                    result.add(neighbor);
                    if (kind == PASSABLE) queue.enqueue(neighbor);
                }
            }
        }
        return result;
    }

    /** A one-block passage widening on both sides marks the entrance to a separate room. */
    private static boolean opensIntoRoom(Cells cells, long from, long to, Direction direction) {
        if (direction.getAxis() == Direction.Axis.Y) return false;
        Direction side = direction.getClockWise();
        Direction other = side.getOpposite();
        return cells.at(BlockPos.offset(from, side)) != PASSABLE
            && cells.at(BlockPos.offset(from, other)) != PASSABLE
            && cells.at(BlockPos.offset(to, side)) == PASSABLE
            && cells.at(BlockPos.offset(to, other)) == PASSABLE;
    }
}
