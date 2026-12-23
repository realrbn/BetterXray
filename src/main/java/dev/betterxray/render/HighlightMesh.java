package dev.betterxray.render;

//? if >=26.3 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.betterxray.compat.IrisCompat;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Highlight boxes kept in GPU buffers instead of being written again as gizmo lines every frame, one
 * buffer per region of 4x4x4 sections. Only regions that have not changed for a moment and lie as a
 * whole within the highlight range, away from the camera, are drawn from their buffer. {@link
 * HighlightCache} draws every other box as a gizmo, so an outdated buffer is never shown. Both use
 * vanilla's line render type in the same always-on-top pass and look the same.
 *
 * <p>Client thread only. Not used under a shader pack: Iris needs its own pipeline for these lines
 * ({@link OnTopGizmos}).
 */
public final class HighlightMesh {
    /** Sections per region edge, as a shift. */
    private static final int REGION_SHIFT = 2;
    private static final int REGION_BLOCKS = 16 << REGION_SHIFT;
    /** Regions closer to the camera use gizmos, whose lines vanilla clips at the near plane. */
    private static final double NEAR = 16.0;
    /** A region is only built when it has not changed for this many ticks (a scan fills it bit by bit). */
    private static final int QUIET_TICKS = 5;
    /** Build time per frame; at least one region is built. */
    private static final long BUILD_NANOS = 1_000_000L;
    /** Twelve edges of four vertices (the vertex builder doubles both ends of a line) and six indices. */
    private static final int BOX_VERTICES = 48, BOX_INDICES = 72;
    /** Boxes per draw call, so vanilla's shared index buffer stays small. */
    private static final int DRAW_BOXES = 1024;

    /** The boxes of one region, as the current settings draw them. */
    interface Source {
        void boxes(long region, Output out);
    }

    interface Output {
        /** {@code chunkX}, {@code chunkZ}: the chunk that decides whether the box is within the render distance. */
        void box(AABB box, int color, int chunkX, int chunkZ);
    }

    private static final class Region {
        final long key;
        boolean dirty = true;
        int changedTick;
        GpuBuffer vertices;
        int boxes;
        AABB bounds;
        int minChunkX, maxChunkX, minChunkZ, maxChunkZ;
        /** Drawn from its buffer in this frame (or outside the view), so not as gizmos. */
        boolean covered;

        Region(long key) { this.key = key; }

        double originX() { return SectionPos.x(key) * (double)REGION_BLOCKS; }
        double originY() { return SectionPos.y(key) * (double)REGION_BLOCKS; }
        double originZ() { return SectionPos.z(key) * (double)REGION_BLOCKS; }

        void close() {
            if (vertices != null) vertices.close();
            vertices = null;
            boxes = 0;
            covered = false;
        }
    }

    private static final Long2ObjectOpenHashMap<Region> regions = new Long2ObjectOpenHashMap<>();
    /** Regions to draw in the always-on-top pass of this frame. */
    private static final List<Region> visible = new ArrayList<>();
    private static final List<PreparedRenderType> prepared = new ArrayList<>();
    private static Vec3 camera = Vec3.ZERO;
    private static int ticks;
    private static boolean disabled;

    private HighlightMesh() {}

    static long region(int sectionX, int sectionY, int sectionZ) {
        return SectionPos.asLong(sectionX >> REGION_SHIFT, sectionY >> REGION_SHIFT, sectionZ >> REGION_SHIFT);
    }

    static long region(long section) {
        return region(SectionPos.x(section), SectionPos.y(section), SectionPos.z(section));
    }

    static void forEachSection(long region, LongConsumer action) {
        int x = SectionPos.x(region) << REGION_SHIFT, y = SectionPos.y(region) << REGION_SHIFT, z = SectionPos.z(region) << REGION_SHIFT;
        int size = 1 << REGION_SHIFT;
        for (int dy = 0; dy < size; dy++) for (int dz = 0; dz < size; dz++) for (int dx = 0; dx < size; dx++)
            action.accept(SectionPos.asLong(x + dx, y + dy, z + dz));
    }

    static void tick() { ticks++; }

    /** Nothing is drawn from buffers until {@link #prepare} chose it for this frame. */
    static void beginFrame() { visible.clear(); }

    /** The boxes of a region changed: gizmos draw them until its buffer is built again. */
    static void changed(long key) {
        Region region = regions.computeIfAbsent(key, Region::new);
        region.dirty = true;
        region.covered = false;
        region.changedTick = ticks;
    }

    static void clear() {
        if (regions.isEmpty()) return;
        for (Region region : regions.values()) region.close();
        regions.clear();
        visible.clear();
    }

    /** Draws gizmos only, to compare both ways (used by tests). */
    public static void setDisabled(boolean value) { disabled = value; }

    /** Boxes drawn from buffers in the last frame (used by tests). */
    public static int drawnBoxes() {
        int boxes = 0;
        for (Region region : visible) boxes += region.boxes;
        return boxes;
    }

    /** True when this frame draws the boxes of the region from its buffer, or none of them is in view. */
    static boolean covers(long key) {
        Region region = regions.get(key);
        return region != null && region.covered;
    }

    /**
     * Chooses what this frame draws from buffers and builds missing ones.
     *
     * @param view  render distance in chunks
     * @param range highlight range in blocks, infinite when it follows the render distance
     * @return boxes drawn from buffers
     */
    static int prepare(Vec3 eye, Frustum frustum, int view, double range, Source source) {
        visible.clear();
        camera = eye;
        boolean usable = !disabled && !IrisCompat.packInUse();
        int chunkX = SectionPos.blockToSectionCoord(eye.x), chunkZ = SectionPos.blockToSectionCoord(eye.z);
        long start = System.nanoTime();
        boolean mayBuild = usable;
        int boxes = 0;
        for (var it = regions.values().iterator(); it.hasNext(); ) {
            Region region = it.next();
            region.covered = false;
            if (!usable) continue;
            if (region.dirty) {
                if (!mayBuild || ticks - region.changedTick < QUIET_TICKS) continue;
                double x = region.originX(), y = region.originY(), z = region.originZ();
                if (!frustum.isVisible(new AABB(x, y, z, x + REGION_BLOCKS, y + REGION_BLOCKS, z + REGION_BLOCKS))) continue;
                build(region, source);
                mayBuild = System.nanoTime() - start < BUILD_NANOS;
                if (region.boxes == 0) {
                    it.remove();
                    continue;
                }
            }
            if (region.minChunkX < chunkX - view || region.maxChunkX > chunkX + view
                || region.minChunkZ < chunkZ - view || region.maxChunkZ > chunkZ + view) continue;
            AABB bounds = region.bounds;
            if (bounds.distanceToSqr(eye) < NEAR * NEAR) continue;
            double farX = Math.max(Math.abs(bounds.minX - eye.x), Math.abs(bounds.maxX - eye.x));
            double farY = Math.max(Math.abs(bounds.minY - eye.y), Math.abs(bounds.maxY - eye.y));
            double farZ = Math.max(Math.abs(bounds.minZ - eye.z), Math.abs(bounds.maxZ - eye.z));
            if (farX * farX + farY * farY + farZ * farZ > range * range) continue;
            region.covered = true;
            if (!frustum.isVisible(bounds)) continue;
            visible.add(region);
            boxes += region.boxes;
        }
        if (!visible.isEmpty()) {
            // Grown together with vanilla's own requests before the frame is drawn.
            RenderSystem.getSequentialBuffer(PrimitiveTopology.LINES).requestIndexCount(DRAW_BOXES * BOX_INDICES);
        }
        return boxes;
    }

    /** Collects the vertices of a region, relative to its origin. */
    private static final class Writer implements Output {
        private final Region region;
        private final BufferBuilder out;
        int boxes;
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;

        Writer(Region region, BufferBuilder out) {
            this.region = region;
            this.out = out;
            region.minChunkX = region.minChunkZ = Integer.MAX_VALUE;
            region.maxChunkX = region.maxChunkZ = Integer.MIN_VALUE;
        }

        @Override public void box(AABB box, int color, int chunkX, int chunkZ) {
            float x0 = (float)(box.minX - region.originX()), x1 = (float)(box.maxX - region.originX());
            float y0 = (float)(box.minY - region.originY()), y1 = (float)(box.maxY - region.originY());
            float z0 = (float)(box.minZ - region.originZ()), z1 = (float)(box.maxZ - region.originZ());
            for (int i = 0; i < 4; i++) {
                boolean low = (i & 1) == 0, near = (i & 2) == 0;
                float x = low ? x0 : x1, y = low ? y0 : y1, z = near ? z0 : z1;
                edge(x0, y, z, x1, y, z, color, 1, 0, 0);
                edge(x, y0, z, x, y1, z, color, 0, 1, 0);
                y = near ? y0 : y1;
                edge(x, y, z0, x, y, z1, color, 0, 0, 1);
            }
            boxes++;
            minX = Math.min(minX, box.minX); maxX = Math.max(maxX, box.maxX);
            minY = Math.min(minY, box.minY); maxY = Math.max(maxY, box.maxY);
            minZ = Math.min(minZ, box.minZ); maxZ = Math.max(maxZ, box.maxZ);
            region.minChunkX = Math.min(region.minChunkX, chunkX);
            region.maxChunkX = Math.max(region.maxChunkX, chunkX);
            region.minChunkZ = Math.min(region.minChunkZ, chunkZ);
            region.maxChunkZ = Math.max(region.maxChunkZ, chunkZ);
        }

        private void edge(float ax, float ay, float az, float bx, float by, float bz, int color, float nx, float ny, float nz) {
            out.addVertex(ax, ay, az).setNormal(nx, ny, nz).setColor(color).setLineWidth(HighlightCache.BOX_STROKE);
            out.addVertex(bx, by, bz).setNormal(nx, ny, nz).setColor(color).setLineWidth(HighlightCache.BOX_STROKE);
        }
    }

    private static void build(Region region, Source source) {
        region.close();
        region.dirty = false;
        RenderType lines = RenderTypes.lines();
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(64 * BOX_VERTICES * lines.format().getVertexSize())) {
            Writer writer = new Writer(region, new BufferBuilder(bytes, lines.primitiveTopology(), lines.format()));
            source.boxes(region.key, writer);
            if (writer.boxes == 0) return;
            try (MeshData mesh = writer.out.buildOrThrow()) {
                if (mesh.drawState().vertexCount() != writer.boxes * BOX_VERTICES)
                    throw new IllegalStateException("Unexpected line layout: " + mesh.drawState());
                region.vertices = RenderSystem.getDevice().createBuffer(() -> "Better X-Ray highlight boxes",
                    GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
            region.boxes = writer.boxes;
            region.bounds = new AABB(writer.minX, writer.minY, writer.minZ, writer.maxX, writer.maxY, writer.maxZ);
        }
    }

    /** Whether the always-on-top pass has to run for this frame's buffers. */
    public static boolean hasDraws() { return !visible.isEmpty(); }

    /** Before the always-on-top pass opens: the view matrix of every region, relative to its origin. */
    public static void beginPass() {
        prepared.clear();
        if (visible.isEmpty()) return;
        // prepare() scales the view a little towards the camera (layering) after this offset, which must
        // therefore be scaled as well: the same positions as camera-relative vertices give.
        Matrix4f layer = new Matrix4f();
        var layering = LayeringTransform.VIEW_OFFSET_Z_LAYERING.getModifier();
        if (layering != null) layering.accept(layer);
        Vector3f offset = new Vector3f();
        var modelView = RenderSystem.getModelViewStack();
        for (Region region : visible) {
            offset.set(region.originX() - camera.x, region.originY() - camera.y, region.originZ() - camera.z);
            modelView.pushMatrix();
            modelView.translate(layer.transformDirection(offset));
            prepared.add(RenderTypes.lines().prepare());
            modelView.popMatrix();
        }
    }

    public static void draw(RenderPass pass) {
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.LINES);
        for (int i = 0; i < prepared.size(); i++) {
            Region region = visible.get(i);
            for (int first = 0; first < region.boxes; first += DRAW_BOXES) {
                int count = Math.min(DRAW_BOXES, region.boxes - first);
                prepared.get(i).drawFromBuffer(new StagedVertexBuffer.ExecuteInfo(region.vertices, null, indices.type(),
                    first * BOX_VERTICES, 0, count * BOX_INDICES, PrimitiveTopology.LINES), pass);
            }
        }
        prepared.clear();
    }
}
//?}
