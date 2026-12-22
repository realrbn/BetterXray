package dev.betterxray.render;

import dev.betterxray.config.BlockSelection;
import dev.betterxray.XRayClient;
import dev.betterxray.config.XRayConfig;
import dev.betterxray.config.XRayConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LightLayer;
//? if >=26.1 {
import net.minecraft.world.level.BlockAndLightGetter;
//?} else {
/*import net.minecraft.world.level.BlockAndTintGetter;
*///?}
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Set;

public final class XRayState {
    /** {@code enabled}: X-Ray switch; {@code caveFind}: Cave-Find switch. Either one activates the X-Ray view. */
    public record Snapshot(boolean enabled, boolean caveFind, float opacity, boolean water, boolean lava, Set<Block> visible,
                           boolean wireframe, float wireframeOpacity) {
        public boolean selected(BlockState state) { return visible.contains(state.getBlock()); }
        public boolean active() { return enabled || caveFind; }
    }
    private static volatile boolean wireframeUnavailable;
    private static volatile boolean supported = true;
    private static volatile boolean faintUnsupported;
    private static volatile boolean faintEncoded;
    private static volatile CaveMode caveMode = CaveMode.SKY;
    public static boolean caveFindAvailable() { return caveMode != CaveMode.DISABLED; }
    static boolean setCaveMode(CaveMode mode) {
        if (caveMode == mode) return false;
        caveMode = mode;
        return true;
    }
    public static Snapshot get() { return view.snapshot(); }

    /**
     * The published snapshot plus everything the meshing derives from it and the renderer state,
     * computed once per change ({@link #publish}, the setters) instead of per quad or vertex.
     * {@code alphas[a]} is source alpha {@code a} scaled by {@code terrainOpacity}, already shifted
     * into the alpha byte.
     */
    private record View(Snapshot snapshot, boolean enabled, boolean caveFind, boolean selecting, boolean wireframe,
                        boolean hideTerrain, boolean hideFaintModels, float terrainOpacity, int[] alphas, int[] modelAlphas) {}
    private static volatile View view = derive(new Snapshot(false, false, .15f, true, true, Set.of(), false, 1f));

    private static View derive(Snapshot s) {
        boolean enabled = supported && s.active();
        boolean noFaint = noFaintTerrain();
        boolean wireframe = enabled && s.wireframe() && !wireframeUnavailable && !noFaint;
        float terrainOpacity = wireframe ? Math.min(s.wireframeOpacity(), MAX_LINE_OPACITY) : s.opacity();
        return new View(s, enabled, supported && s.caveFind(), supported && s.enabled(), wireframe,
            enabled && (noFaint || (s.opacity() <= 0f && !wireframe)),
            enabled && (s.opacity() <= 0f || faintUnsupported),
            terrainOpacity, alphaTable(terrainOpacity), alphaTable(s.opacity()));
    }

    private static int[] alphaTable(float opacity) {
        int[] table = new int[256];
        for (int a = 0; a < 256; a++) table[a] = Math.round(a * opacity) << 24;
        return table;
    }

    /** Recomputes the derived view after a renderer state change (shader reload, device, compatibility). */
    public static synchronized void refresh() { view = derive(view.snapshot()); }

    /**
     * The terrain meshes of both snapshots are the same: both have the X-Ray view off, or every
     * value the meshing reads is equal. The preset only counts while the X-Ray switch is on, the
     * opacity only outside the Wireframe mode (in it, the line opacity is meshed instead).
     */
    public static boolean meshEquals(Snapshot a, Snapshot b) {
        if (!a.active() && !b.active()) return true;
        if (a.enabled() != b.enabled() || a.caveFind() != b.caveFind() || a.water() != b.water() || a.lava() != b.lava()
            || a.wireframe() != b.wireframe()) return false;
        if (a.enabled() && !a.visible().equals(b.visible())) return false;
        boolean lines = a.wireframe() && !wireframeUnavailable && !faintUnsupported;
        // Faint block-entity models read the opacity while drawing, not from the meshes.
        if (lines) return Math.min(a.wireframeOpacity(), MAX_LINE_OPACITY) == Math.min(b.wireframeOpacity(), MAX_LINE_OPACITY);
        return a.opacity() == b.opacity();
    }

    /** Only the blocks of the preset differ, while the X-Ray switch is on in both snapshots. */
    public static boolean onlyPresetChanged(Snapshot a, Snapshot b) {
        return a.enabled() && b.enabled() && !a.visible().equals(b.visible())
            && meshEquals(a, new Snapshot(b.enabled(), b.caveFind(), b.opacity(), b.water(), b.lava(), a.visible(),
                b.wireframe(), b.wireframeOpacity()));
    }
    /** True while the X-Ray view is meshed: X-Ray, Cave-Find or both are on. */
    public static boolean enabled() { return view.enabled() && inRange(); }
    /** A limited window leaves normal translucent sections outside it that still need sorting. */
    public static boolean skipResorts() { return view.enabled() && !TerrainRange.limited(); }
    public static boolean caveFind() { return view.caveFind() && inRange(); }
    /**
     * Block of the active preset while the X-Ray switch is on. Cave-Find alone only shows caves:
     * preset blocks are then ordinary terrain (a cave wall, faint or hidden like the rest).
     */
    public static boolean selected(BlockState state) {
        View v = view;
        return v.selecting() && inRange() && v.snapshot().selected(state);
    }
    /**
     * Selected blocks keep the faces the renderer would cull (ores enclosed in stone stay complete),
     * except toward another selected block: its opaque model hides the face, so the renderer's own
     * culling decides as usual. Large veins and common blocks in a preset mesh far fewer faces.
     */
    public static boolean keepCulledFace(BlockGetter level, BlockPos pos, Direction face) {
        return face == null || !selected(level.getBlockState(pos.relative(face)));
    }
    /** Lowest directional brightness of selected quads, so ores stay bright on every side. */
    public static final float SELECTED_MIN_BRIGHTNESS = 0.8f;
    /** Lowest directional brightness of Cave-Find walls: more of their shade stays so their shape is readable. */
    public static final float CAVE_MIN_BRIGHTNESS = 0.5f;
    /** Opacity 0%: unselected terrain is not emitted at all instead of drawn fully transparent. */
    public static boolean hideTerrain() { return view.hideTerrain() && inRange(); }
    /**
     * Faint terrain cannot be drawn: shader pack (IrisCompat) or, on 26.4 with vanilla meshing, an
     * unpatched terrain shader (TerrainShaderPatch). Indigo's and Sodium's terrain shaders (and Iris'
     * programs on top of Sodium) have real vertex alpha.
     */
    private static boolean noFaintTerrain() {
        //? if (fabric || forge) && >=26.4 {
        /*return faintUnsupported || (!dev.betterxray.compat.Platform.indigoTerrain()
            && !dev.betterxray.compat.Platform.sodiumLoaded() && !TerrainShaderPatch.applied());
        *///?} else
        return faintUnsupported;
    }
    /**
     * Faint block-entity models are not drawn: they follow the terrain opacity in the Wireframe
     * mode too, where the terrain itself is always meshed.
     */
    public static boolean hideFaintModels() { return view.hideFaintModels(); }
    /**
     * Wireframe mode: the unselected terrain of the X-Ray view is drawn as lines (the translucent
     * terrain pipeline with a line polygon mode, XRayPipelines) with their own opacity. Off while
     * the device has no line polygon mode or the shader pack cannot draw faint terrain.
     */
    public static boolean wireframe() { return view.wireframe(); }
    /** The device cannot draw polygons as lines (RendererCompatibility). */
    public static void setWireframeUnavailable(boolean value) { wireframeUnavailable = value; refresh(); }
    public static boolean wireframeUnavailable() { return wireframeUnavailable; }
    /** Opacity baked into unselected terrain quads: the line opacity in the Wireframe mode. */
    public static float terrainOpacity() { return view.terrainOpacity(); }
    /**
     * Lines are never meshed fully opaque (alpha 254 of 255 at most): Sodium 0.8 moves translucent
     * quads with an opaque sprite and opaque vertices back to the solid pass, where they would be filled.
     */
    private static final float MAX_LINE_OPACITY = 254 / 255f;
    public static int terrainAlpha(int argb) {
        return (argb & 0x00ffffff) | view.alphas()[argb >>> 24];
    }
    /** The active shader pack cannot draw faint terrain (IrisCompat): it is hidden as at 0 %. */
    public static boolean faintUnsupported() { return faintUnsupported; }
    public static void setFaintUnsupported(boolean value) { faintUnsupported = value; refresh(); }
    /** Experimental: faint terrain under such a pack is drawn through the shader opacity patch instead. */
    public static boolean faintEncoded() { return faintEncoded; }
    public static void setFaintEncoded(boolean value) { faintEncoded = value; }
    public static void setSupported(boolean value) { supported = value; refresh(); }
    public static boolean supported() { return supported; }
    /**
     * "Hide Mobs" while the X-Ray view is on. Read from the config (not the snapshot) so that
     * switching it needs no chunk rebuild; callers keep ESP targets visible themselves. In the
     * "behind walls" mode a mob the camera can see directly stays visible (MobOcclusion).
     */
    public static boolean hideMob(Entity entity) {
        if (!enabled() || !(entity instanceof Mob)) return false;
        return switch (XRayConfigManager.get().hideMobs) {
            case OFF -> false;
            case WALLS -> MobOcclusion.occluded(entity);
            case ALL -> true;
        };
    }
    public static boolean hideFluid(FluidState fluid) {
        View v = view;
        return v.enabled() && inRange() && ((fluid.is(FluidTags.WATER) && !v.snapshot().water()) || (fluid.is(FluidTags.LAVA) && !v.snapshot().lava()));
    }
    /** Faint block-entity model color: the terrain opacity (not the line opacity) applied to its alpha. */
    public static int alpha(int argb) {
        return (argb & 0x00ffffff) | view.modelAlphas()[argb >>> 24];
    }

    /**
     * Cave-Find: sky light up to which open space can be a cave. Above it (open sky, shade under
     * trees and overhangs) nothing is a cave; between 1 and this value (cave entrances, rooms with
     * a door) only space with a solid roof above counts.
     */
    public static final int CAVE_SKY_LIGHT = 7;

    /**
     * Cave-Find: {@code face} of the block at {@code pos} borders cave space ({@link #caveSpace}) that
     * is not the player's own air space ({@link CavePocket}). Such faces stay opaque and fully lit
     * while the rest of the unselected terrain follows the X-Ray opacity. Meshing threads only;
     * column scans beyond the section copy use the loaded client world.
     */
    //? if >=26.1 {
    public static boolean caveFace(BlockAndLightGetter level, BlockPos pos, Direction face) {
    //?} else {
    /*public static boolean caveFace(BlockAndTintGetter level, BlockPos pos, Direction face) {
    *///?}
        if (face == null || !caveFind()) return false;
        BlockPos neighbor = pos.relative(face);
        int sectionTop = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(pos.getY())) + 15;
        // Scans end at the top of the section above the meshed one (vanilla's section copy ends there).
        int maxY = sectionTop + 16;
        // Sodium's copy only reaches 2 blocks past the meshed section and reads as dark air beyond.
        int reachTop = sectionTop + CaveMode.SLICE_MARGIN;
        return cachedCaveSpace(level, neighbor, maxY, reachTop);
    }

    /**
     * Cave-Find results of one section compile on this meshing thread: a cell is asked for by up to
     * six neighboring blocks (and again per quad), and fluids or dim cells scan their column upward.
     * Only used between {@link #beginCompile(SectionPos)} and {@link #endCompile()} (vanilla and Indigo
     * SectionCompiler on 26.x: FluidOrderMixin; Sodium 0.8+: SodiumBlockMixin), where the world copy
     * and {@code maxY} stay the same; a different world copy also starts over. The player's own air
     * space is pinned for the whole task, including its fluids.
     */
    private static final class CaveMemo {
        boolean active, outside;
        CaveMode mode;
        CaveExposure exposure;
        LongOpenHashSet pocket;
        Object level;
        /** Packed position to 2 (cave space) or 1 (not); absent cells read as 0. */
        final Long2ByteOpenHashMap space = new Long2ByteOpenHashMap();
    }
    private static final ThreadLocal<CaveMemo> CAVE_MEMO = ThreadLocal.withInitial(CaveMemo::new);

    private static boolean inRange() {
        return !TerrainRange.limited() || !CAVE_MEMO.get().outside;
    }

    public static boolean inRange(BlockPos pos) {
        return TerrainRange.contains(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /** A section compile starts on this thread. */
    public static void beginCompile(SectionPos section) {
        beginCompile();
        CAVE_MEMO.get().outside = !TerrainRange.contains(section.x(), section.z());
    }

    /** Scope a cave query with no terrain section (dimension checks). */
    public static void beginCompile() {
        CaveMemo memo = CAVE_MEMO.get();
        memo.space.clear();
        memo.level = null;
        memo.pocket = CavePocket.snapshot();
        memo.mode = caveMode;
        memo.outside = false;
        memo.active = true;
    }

    /** The section compile on this thread ended; the world copy is not kept. */
    public static void endCompile() {
        CaveMemo memo = CAVE_MEMO.get();
        memo.outside = false;
        memo.active = false;
        memo.pocket = null;
        memo.exposure = null;
        memo.level = null;
        memo.space.clear();
    }

    //? if >=26.1 {
    private static boolean cachedCaveSpace(BlockAndLightGetter level, BlockPos pos, int maxY, int reachTop) {
    //?} else {
    /*private static boolean cachedCaveSpace(BlockAndTintGetter level, BlockPos pos, int maxY, int reachTop) {
    *///?}
        CaveMemo memo = CAVE_MEMO.get();
        if (!memo.active) return !CavePocket.contains(pos) && caveSpace(level, pos, maxY, reachTop)
            && !exposedFace(caveMode, pos, null);
        if (memo.level != level) {
            memo.space.clear();
            memo.exposure = null;
            memo.level = level;
        }
        long key = pos.asLong();
        byte known = memo.space.get(key);
        if (known != 0) return known == 2;
        boolean cave = !memo.pocket.contains(key)
            && caveSpace(level, pos, level.getBlockState(pos), maxY, reachTop, memo.mode)
            && !exposedFace(memo.mode, pos, memo);
        memo.space.put(key, cave ? (byte)2 : (byte)1);
        return cave;
    }

    // Hide exterior faces without cutting the player's chamber into pieces at an open ledge.
    private static boolean exposedFace(CaveMode mode, BlockPos pos, CaveMemo memo) {
        if (mode != CaveMode.NETHER && mode != CaveMode.END && mode != CaveMode.END_WITH_SKY) return false;
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null || CaveMode.forLevel(world) != mode) return true;
        if (memo == null) return new CaveExposure(mode).exposed(world, pos);
        if (memo.exposure == null) memo.exposure = new CaveExposure(mode);
        return memo.exposure.exposed(world, pos);
    }

    /**
     * Cave-Find: {@code pos} is space inside a cave. Its block does not fill its cell (air, plants,
     * glow lichen, vines, dripstone, carpets, snow layers, rails, torches, fluids; walls covered by
     * them still count) and it is dark: no sky light, or a little sky light under a solid roof.
     * Fluids additionally need a roof or dark air above them within reach, so the floor of deep
     * oceans and lakes under the open sky is no cave while underground lakes and lava pools are.
     * The Nether and End require a floor and ceiling. Only the Nether limits the gap height.
     */
    //? if >=26.1 {
    public static boolean caveSpace(BlockAndLightGetter level, BlockPos pos, int maxY, int reachTop) {
    //?} else {
    /*public static boolean caveSpace(BlockAndTintGetter level, BlockPos pos, int maxY, int reachTop) {
    *///?}
        return caveSpace(level, pos, level.getBlockState(pos), maxY, reachTop, caveMode);
    }

    static boolean caveSpace(ClientLevel level, BlockPos pos, BlockState state) {
        int top = (pos.getY() & ~15) + 31;
        return caveSpace(level, pos, state, top, top, caveMode);
    }

    //? if >=26.1 {
    private static boolean caveSpace(BlockAndLightGetter level, BlockPos pos, BlockState state, int maxY, int reachTop, CaveMode mode) {
    //?} else {
    /*private static boolean caveSpace(BlockAndTintGetter level, BlockPos pos, BlockState state, int maxY, int reachTop, CaveMode mode) {
    *///?}
        if (mode == CaveMode.DISABLED || !openForCave(level, pos, state)) return false;
        if (mode == CaveMode.NETHER || mode == CaveMode.END) return mode.enclosed(level, pos, reachTop);
        int sky = level.getBrightness(LightLayer.SKY, pos);
        if (sky > CAVE_SKY_LIGHT) return false;
        if (mode == CaveMode.END_WITH_SKY) return mode.enclosed(level, pos, reachTop);
        if (sky == 0 && state.getFluidState().isEmpty()) return true;
        return covered(level, pos, maxY, reachTop);
    }

    /** The block does not fill its cell: a wall face next to it stays visible. */
    public static boolean openForCave(BlockGetter level, BlockPos pos, BlockState state) {
        return state.isAir() || !state.isCollisionShapeFullBlock(level, pos);
    }

    /**
     * Above {@code pos}, through fluids and open blocks, comes a solid roof or dark air (no sky light,
     * i.e. sealed from the sky) before the open sky or {@code maxY}.
     *
     * <p>Above {@code reachTop} the meshing copy may not hold the cells: Sodium's world slice ends
     * 2 blocks past the meshed section and answers air without sky light there, which read as a roof
     * of dark air (the floor of every ocean deeper than that became a cave). Those cells are read from
     * the client level; vanilla's section copy reads its light from there as well.
     */
    //? if >=26.1 {
    private static boolean covered(BlockAndLightGetter level, BlockPos pos, int maxY, int reachTop) {
    //?} else {
    /*private static boolean covered(BlockAndTintGetter level, BlockPos pos, int maxY, int reachTop) {
    *///?}
        BlockPos.MutableBlockPos above = pos.mutable();
        for (int y = pos.getY() + 1; y <= Math.min(maxY, reachTop); y++) {
            above.setY(y);
            BlockState state = level.getBlockState(above);
            boolean fluid = !state.getFluidState().isEmpty();
            if (!fluid && state.canOcclude() && state.isCollisionShapeFullBlock(level, above)) return true;
            int sky = level.getBrightness(LightLayer.SKY, above);
            if (sky >= 15) return false;
            if (!fluid && sky == 0) return true;
        }
        if (maxY <= reachTop) return false;
        ClientLevel live = Minecraft.getInstance().level;
        if (live == null) return false;
        try {
            for (int y = Math.max(pos.getY(), reachTop) + 1; y <= maxY; y++) {
                above.setY(y);
                BlockState state = live.getBlockState(above);
                boolean fluid = !state.getFluidState().isEmpty();
                if (!fluid && state.canOcclude() && state.isCollisionShapeFullBlock(live, above)) return true;
                int sky = live.getBrightness(LightLayer.SKY, above);
                if (sky >= 15) return false;
                if (!fluid && sky == 0) return true;
            }
        } catch (RuntimeException e) {
            // Read off the render thread while the chunk changes: treat it as no cave; the change remeshes the section.
            return false;
        }
        return false;
    }

    /**
     * Cave-Find for renderers that choose the chunk layer per block (vanilla block renderer and
     * Sodium 0.5 before 1.21.11): any face of the block borders underground air.
     */
    //? if >=26.1 {
    public static boolean caveBlock(BlockAndLightGetter level, BlockPos pos) {
    //?} else {
    /*public static boolean caveBlock(BlockAndTintGetter level, BlockPos pos) {
    *///?}
        if (!caveFind()) return false;
        for (Direction face : Direction.values()) if (caveFace(level, pos, face)) return true;
        return false;
    }

    public static void publish(XRayConfig config) {
        config.sanitize();
        TerrainRange.configure(config.xrayRangeBlocks);
        Set<Block> blocks = BlockSelection.resolve(config.getActiveVisibleBlocks(),
            id -> XRayClient.LOGGER.warn("[XRay] Ignoring unknown block ID: {}", id));
        Snapshot snapshot = new Snapshot(config.enabled, config.caveFind && caveFindAvailable(), config.terrainOpacity,
            config.showWater, config.showLava, Set.copyOf(blocks),
            config.wireframe, config.wireframeOpacity);
        synchronized (XRayState.class) { view = derive(snapshot); }
    }

    /**
     * True when the tags of the active preset now cover other blocks than the published snapshot,
     * for example after joining a world (tags bound) or a data pack reload.
     */
    public static boolean tagsChanged(XRayConfig config) {
        var entries = config.getActiveVisibleBlocks();
        return BlockSelection.hasTags(entries) && !BlockSelection.resolve(entries, null).equals(view.snapshot().visible());
    }
}
