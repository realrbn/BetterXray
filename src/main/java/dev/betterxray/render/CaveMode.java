package dev.betterxray.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

/** How to distinguish a cave from outdoor space in the current level. */
enum CaveMode {
    SKY, NETHER, END, END_WITH_SKY, DISABLED;

    static CaveMode forLevel(ClientLevel level) {
        if (level == null) return SKY;
        if (level.dimension() == Level.NETHER) return NETHER;
        boolean sky = level.dimensionType().hasSkyLight();
        if (level.dimension() == Level.END) return sky ? END_WITH_SKY : END;
        return sky ? SKY : DISABLED;
    }

    // Measure the whole gap so the floor and ceiling agree, even across section boundaries.
    private static final int MAX_NETHER_GAP = 16;
    // Sodium copies this many rows above and below each 16-block section.
    static final int SLICE_MARGIN = 2;

    /** In the End, only a missing floor or ceiling opens a column to the void or sky. */
    boolean enclosed(BlockGetter level, BlockPos pos, int reachTop) {
        int reachBottom = reachTop - 15 - 2 * SLICE_MARGIN;
        // All probes share one chunk. The player search can read it directly. Mesh workers
        // use their section copy first and only look up the loaded chunk outside its bounds.
        BlockGetter column = level;
        if (level instanceof ClientLevel client) {
            column = client.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (column == null) return false;
        }
        BlockPos.MutableBlockPos probe = pos.mutable();
        int step = 1;
        // Only the Nether has a continuous roof. Applying its gap limit in the End would split
        // one chamber into disconnected ledges whenever the middle towers above the edges.
        int remaining = this == NETHER ? MAX_NETHER_GAP + 1 : level.getHeight();
        while (remaining-- > 0) {
            probe.setY(probe.getY() + step);
            if (column == level && (probe.getY() < reachBottom || probe.getY() > reachTop)) {
                ClientLevel world = Minecraft.getInstance().level;
                if (world == null || forLevel(world) != this) return false;
                column = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                if (column == null) return false;
            }
            if (column.isOutsideBuildHeight(probe)) return false;
            var state = column.getBlockState(probe);
            if (XRayState.openForCave(column, probe, state)) continue;
            if (step < 0) return true;
            step = -1;
            probe.setY(pos.getY());
        }
        return false;
    }
}
