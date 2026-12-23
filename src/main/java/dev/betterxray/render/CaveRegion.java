package dev.betterxray.render;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A six-connected chamber search. Only the finished space is shared with mesh workers. */
final class CaveRegion {
    static final byte SOLID = 1, EDGE = 2, PASSABLE = 3;
    // Interconnected ravines can span the whole loaded world. The caller bounds the time per step.
    private static final int MAX_CELLS = 131072;
    /** Cells between two looks at the clock. */
    private static final int CLOCK_CELLS = 64;
    private static final Direction[] DIRECTIONS = Direction.values();

    interface Cells {
        byte at(long key);
    }

    private final Cells cells;
    private final Long2ByteOpenHashMap kinds = new Long2ByteOpenHashMap();
    private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
    final LongOpenHashSet space = new LongOpenHashSet();

    CaveRegion(Cells cells, BlockPos start) {
        this.cells = cells;
        space.add(start.asLong());
        queue.enqueue(start.asLong());
    }

    /**
     * Resume the same search next tick until the entire chamber is ready to publish at once. Each step
     * takes about {@code nanos}; it always gets at least {@link #CLOCK_CELLS} cells further.
     */
    boolean advance(long nanos) {
        long start = System.nanoTime();
        for (int step = 1; !queue.isEmpty(); step++) {
            if (step % CLOCK_CELLS == 0 && System.nanoTime() - start >= nanos) return false;
            long current = queue.dequeueLong();
            for (Direction direction : DIRECTIONS) {
                long neighbor = BlockPos.offset(current, direction);
                if (space.contains(neighbor)) continue;
                byte kind = kind(neighbor);
                if (kind == SOLID) continue;
                if (kind == PASSABLE) {
                    // Reject the crossing, not the cell. It may be accessible around a pillar.
                    if (opensIntoRoom(current, neighbor, direction)) continue;
                    queue.enqueue(neighbor);
                }
                // Include wall decorations, but never propagate through collision shapes.
                space.add(neighbor);
                if (space.size() >= MAX_CELLS) return true;
            }
        }
        return queue.isEmpty();
    }

    private byte kind(long key) {
        byte kind = kinds.get(key);
        if (kind == 0) {
            kind = cells.at(key);
            kinds.put(key, kind);
        }
        return kind;
    }

    private boolean opensIntoRoom(long from, long to, Direction direction) {
        if (direction.getAxis() == Direction.Axis.Y) {
            // A shaft must widen on both axes. A single wider layer is common on stairs.
            return widens(from, to, Direction.EAST) && widens(from, to, Direction.SOUTH);
        }
        return widens(from, to, direction.getClockWise());
    }

    /** A passage one or two blocks wide ends where the space opens past both of its walls. */
    private boolean widens(long from, long to, Direction side) {
        Direction other = side.getOpposite();
        boolean left = kind(BlockPos.offset(from, side)) == PASSABLE;
        boolean right = kind(BlockPos.offset(from, other)) == PASSABLE;
        if (left && right) return false;
        if (left && kind(BlockPos.offset(BlockPos.offset(from, side), side)) == PASSABLE) return false;
        if (right && kind(BlockPos.offset(BlockPos.offset(from, other), other)) == PASSABLE) return false;
        long a = BlockPos.offset(to, side), b = BlockPos.offset(to, other);
        return kind(a) == PASSABLE && kind(b) == PASSABLE
            && (!left || kind(BlockPos.offset(a, side)) == PASSABLE)
            && (!right || kind(BlockPos.offset(b, other)) == PASSABLE);
    }
}
