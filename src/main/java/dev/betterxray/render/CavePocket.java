package dev.betterxray.render;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The player's own chamber. Published sets are immutable for the lifetime of every mesh task.
 * While the player stays inside, it is only searched again after something it depends on changed
 * ({@link #changed}).
 */
public final class CavePocket {
    /** At most one new search per this many ticks while the player stays inside. */
    private static final int REFRESH_TICKS = 5;
    /** Without a reported change, search again this rarely, for changes that bypass the hooks (other mods). */
    private static final int UNCHANGED_REFRESH_TICKS = 100;
    /** Search time per tick: the player waits for a chamber just entered, not for a refresh. */
    private static final long ENTER_NANOS = 4_000_000L, REFRESH_NANOS = 1_000_000L;
    private static final int RECENTER = 16;
    private static final int MAX_DIRTY_SECTIONS = 512;
    private static final LongOpenHashSet EMPTY = new LongOpenHashSet();
    private static volatile LongOpenHashSet pocket = EMPTY;
    private static BlockPos anchor;
    private static CaveRegion search;
    private static ClientLevel lastLevel;
    private static int ticks;
    /**
     * Chunk columns the published chamber / the running search read. A cell depends on nothing outside
     * its own column: its block, its light and the blocks above and below it.
     */
    private static LongOpenHashSet columns = EMPTY;
    private static LongOpenHashSet searchColumns = EMPTY;
    /** Something changed in those columns since the last search started. */
    private static boolean changed;
    /** Searches started (used by tests). */
    private static int searches;

    private CavePocket() {}

    static LongOpenHashSet snapshot() {
        return pocket;
    }

    public static boolean contains(BlockPos pos) {
        return snapshot().contains(pos.asLong());
    }

    public static int searches() {
        return searches;
    }

    /** Blocks, light or the chunk itself changed in a chunk column of {@code level}. Client thread only. */
    public static void changed(ClientLevel level, int chunkX, int chunkZ) {
        if (level != lastLevel || changed) return;
        long column = SectionPos.asLong(chunkX, 0, chunkZ);
        changed = columns.contains(column) || searchColumns.contains(column);
    }

    public static void tick(Minecraft client, boolean fullRebuild) {
        ClientLevel level = client.level;
        if (level == null || client.player == null || !XRayState.caveFind()) {
            pocket = EMPTY;
            anchor = null;
            search = null;
            lastLevel = null;
            columns = searchColumns = EMPTY;
            ticks = 0;
            return;
        }
        if (level != lastLevel) {
            lastLevel = level;
            pocket = EMPTY;
            search = null;
            anchor = null;
            columns = searchColumns = EMPTY;
            XRayRenderController.requestRebuild();
            fullRebuild = true;
        }

        BlockPos eye = BlockPos.containing(client.player.getEyePosition());
        if (cell(level, eye) != CaveRegion.PASSABLE) {
            eye = eye.below();
            if (cell(level, eye) != CaveRegion.PASSABLE) {
                anchor = null;
                publish(client, EMPTY, fullRebuild);
                return;
            }
        }
        if (search == null) {
            boolean inside = contains(eye);
            // Keep the origin stable in vast caves where the safety limit can cut off the search.
            boolean near = inside && anchor != null && anchor.distSqr(eye) < RECENTER * RECENTER;
            if (inside && !fullRebuild
                && ++ticks < (changed || !near ? REFRESH_TICKS : UNCHANGED_REFRESH_TICKS)) return;
            boolean reuse = near && cell(level, anchor) == CaveRegion.PASSABLE;
            start(level, reuse ? anchor : eye);
        } else if (!contains(eye) && !search.space.contains(eye.asLong())) {
            // The player entered another chamber while the previous search was running.
            start(level, eye);
        }
        if (!search.advance(contains(eye) ? REFRESH_NANOS : ENTER_NANOS)) return;
        if (!search.space.contains(eye.asLong())) {
            // A new wall split the room between the anchor and the player.
            start(level, eye);
            return;
        }
        columns = searchColumns;
        publish(client, search.space, fullRebuild);
    }

    private static void publish(Minecraft client, LongOpenHashSet next, boolean fullRebuild) {
        search = null;
        ticks = 0;
        LongOpenHashSet previous = pocket;
        if (next.equals(previous)) return;
        pocket = next;
        if (!fullRebuild) markChanged(client, previous, next);
    }

    private static void start(ClientLevel level, BlockPos origin) {
        anchor = origin;
        changed = false;
        searches++;
        LongOpenHashSet read = searchColumns = new LongOpenHashSet();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        search = new CaveRegion(key -> {
            pos.set(key);
            read.add(SectionPos.asLong(pos.getX() >> 4, 0, pos.getZ() >> 4));
            return cell(level, pos);
        }, origin);
    }

    private static byte cell(ClientLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) return CaveRegion.SOLID;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return CaveRegion.SOLID;
        BlockState state = chunk.getBlockState(pos);
        if (!XRayState.caveSpace(level, pos, state)) return CaveRegion.SOLID;
        return state.isAir() || state.getCollisionShape(level, pos).isEmpty()
            ? CaveRegion.PASSABLE : CaveRegion.EDGE;
    }

    /** Rebuilds the sections holding faces toward cells that joined or left the pocket. */
    private static void markChanged(Minecraft client, LongOpenHashSet previous, LongOpenHashSet next) {
        LongOpenHashSet sections = new LongOpenHashSet();
        if (!collect(previous, next, sections) || !collect(next, previous, sections)) {
            XRayRenderController.requestRebuild();
            return;
        }
        for (LongIterator it = sections.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            XRayRenderController.setSectionDirty(client, SectionPos.x(section), SectionPos.y(section), SectionPos.z(section));
        }
    }

    /** Include adjacent sections only at their shared face, without six world reads per changed cell. */
    private static boolean collect(LongOpenHashSet a, LongOpenHashSet b, LongOpenHashSet sections) {
        for (LongIterator it = a.iterator(); it.hasNext(); ) {
            long pos = it.nextLong();
            if (b.contains(pos)) continue;
            int x = BlockPos.getX(pos), y = BlockPos.getY(pos), z = BlockPos.getZ(pos);
            int sx = x >> 4, sy = y >> 4, sz = z >> 4;
            sections.add(SectionPos.asLong(sx, sy, sz));
            if ((x & 15) == 0) sections.add(SectionPos.asLong(sx - 1, sy, sz));
            if ((x & 15) == 15) sections.add(SectionPos.asLong(sx + 1, sy, sz));
            if ((y & 15) == 0) sections.add(SectionPos.asLong(sx, sy - 1, sz));
            if ((y & 15) == 15) sections.add(SectionPos.asLong(sx, sy + 1, sz));
            if ((z & 15) == 0) sections.add(SectionPos.asLong(sx, sy, sz - 1));
            if ((z & 15) == 15) sections.add(SectionPos.asLong(sx, sy, sz + 1));
            if (sections.size() > MAX_DIRTY_SECTIONS) return false;
        }
        return true;
    }
}
