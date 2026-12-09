package dev.betterxray.render;

import net.minecraft.core.Direction;

/**
 * 26.x vanilla meshing on Fabric and NeoForge (FluidOrderMixin, FluidMixin): while the X-Ray view is on, the
 * translucent layer is drawn unsorted (TranslucentSortMixin), in meshing order. A section's fluids
 * are therefore meshed in passes, so each fluid block's surface or its other faces can be left out:
 * the side and bottom faces first, then the surfaces below the camera on top of them.
 */
public final class FluidOrder {
    public static final int ALL = 0, SIDES = 1, TOP = 2;
    private static final ThreadLocal<int[]> PHASE = ThreadLocal.withInitial(() -> new int[1]);

    private FluidOrder() {}

    public static void phase(int phase) { PHASE.get()[0] = phase; }

    /** Whether the current pass leaves out fluid faces pointing in {@code direction}. */
    public static boolean skipped(Direction direction) {
        int phase = PHASE.get()[0];
        return phase == SIDES ? direction == Direction.UP : phase == TOP && direction != Direction.UP;
    }
}
