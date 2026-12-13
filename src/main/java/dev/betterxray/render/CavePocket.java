package dev.betterxray.render;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

/** The player's own dark space. Published sets are immutable for the lifetime of every mesh task. */
public final class CavePocket {
    private static final int REFRESH_TICKS = 5;
    private static final int MIN_INTERVAL_TICKS = 3;
    private static final int MAX_DIRTY_SECTIONS = 512;
    private static final LongOpenHashSet EMPTY = new LongOpenHashSet();
    private static volatile LongOpenHashSet pocket = EMPTY;
    private static BlockPos anchor;
    private static long lastEye = Long.MIN_VALUE;
    private static ClientLevel lastLevel;
    private static int ticks;

    private CavePocket() {}

    static LongOpenHashSet snapshot() {
        return pocket;
    }

    public static boolean contains(BlockPos pos) {
        return snapshot().contains(pos.asLong());
    }

    public static void tick(Minecraft client, boolean fullRebuild) {
        ClientLevel level = client.level;
        if (level == null || client.player == null || !XRayState.caveFind()) {
            pocket = EMPTY;
            anchor = null;
            lastEye = Long.MIN_VALUE;
            lastLevel = null;
            ticks = 0;
            return;
        }
        BlockPos eye = BlockPos.containing(client.player.getEyePosition());
        boolean sameLevel = level == lastLevel;
        boolean moved = eye.asLong() != lastEye;
        if (!fullRebuild && sameLevel && ++ticks < (moved ? MIN_INTERVAL_TICKS : REFRESH_TICKS)) return;
        ticks = 0;
        lastEye = eye.asLong();
        lastLevel = level;

        LongOpenHashSet previous = sameLevel ? pocket : EMPTY;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        CaveRegion.Cells cells = key -> {
            pos.set(key);
            if (level.isOutsideBuildHeight(pos)) return CaveRegion.SOLID;
            BlockState state = level.getBlockState(pos);
            if (!XRayState.openForCave(level, pos, state)
                || level.getBrightness(LightLayer.SKY, pos) > XRayState.CAVE_SKY_LIGHT) return CaveRegion.SOLID;
            return state.isAir() || !state.getFluidState().isEmpty() || state.getCollisionShape(level, pos).isEmpty()
                ? CaveRegion.PASSABLE : CaveRegion.EDGE;
        };
        CaveRegion region = CaveRegion.update(cells, eye, sameLevel ? anchor : null, previous);
        anchor = region.anchor();
        LongOpenHashSet next = region.space();
        if (next.equals(previous) && sameLevel) return;
        pocket = next;
        if (!sameLevel) XRayRenderController.requestRebuild();
        else if (!fullRebuild) markChanged(client, level, previous, next);
    }

    /** Rebuilds the sections holding faces toward cells that joined or left the pocket. */
    private static void markChanged(Minecraft client, ClientLevel level, LongOpenHashSet previous, LongOpenHashSet next) {
        LongOpenHashSet sections = new LongOpenHashSet();
        if (!collect(level, previous, next, sections) || !collect(level, next, previous, sections)) {
            XRayRenderController.requestRebuild();
            return;
        }
        for (LongIterator it = sections.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            int x = SectionPos.x(section), y = SectionPos.y(section), z = SectionPos.z(section);
            //? if >=26.1 {
            client.levelExtractor.setSectionDirty(x, y, z);
            //?} else {
            /*client.levelRenderer.setSectionDirty(x, y, z);
            *///?}
        }
    }

    /**
     * Sections of the non-air neighbors (the blocks with faces toward the cell) of every cell in
     * {@code a} but not in {@code b}; false when too many. Changes in open air touch no section.
     */
    private static boolean collect(ClientLevel level, LongOpenHashSet a, LongOpenHashSet b, LongOpenHashSet sections) {
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (LongIterator it = a.iterator(); it.hasNext(); ) {
            long pos = it.nextLong();
            if (b.contains(pos)) continue;
            for (Direction direction : Direction.values()) {
                neighbor.set(BlockPos.offset(pos, direction));
                if (level.getBlockState(neighbor).isAir()) continue;
                sections.add(SectionPos.asLong(SectionPos.blockToSectionCoord(neighbor.getX()),
                    SectionPos.blockToSectionCoord(neighbor.getY()), SectionPos.blockToSectionCoord(neighbor.getZ())));
            }
            if (sections.size() > MAX_DIRTY_SECTIONS) return false;
        }
        return true;
    }
}
