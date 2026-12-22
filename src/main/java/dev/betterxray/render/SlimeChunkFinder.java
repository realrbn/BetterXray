package dev.betterxray.render;

import dev.betterxray.config.XRayConfigManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.11 {
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
*///?}

/** Seed-only lookup. No world chunks are requested or inspected. */
public final class SlimeChunkFinder {
    private static final int MAX_RADIUS = 8;
    private static final int GREEN = 0x193bea58;
    private static final int GREY = 0x859a9a9a;
    record Wall(Vec3 a, Vec3 b, Vec3 c, Vec3 d, AABB bounds) {}
    private record Region(long seed, int x, int z, int radius, int bottom, int top, List<Wall> walls) {}
    private static volatile Region region;

    private SlimeChunkFinder() {}

    public static void tick(Minecraft client) {
        var level = client.level;
        var server = client.getSingleplayerServer();
        var camera = client.getCameraEntity();
        if (!XRayConfigManager.get().slimeChunkFinderEnabled || server == null || level == null
                || camera == null || !Level.OVERWORLD.equals(level.dimension())) {
            region = null;
            return;
        }
        long seed = server.overworld().getSeed();
        int x = camera.getBlockX() >> 4, z = camera.getBlockZ() >> 4;
        int radius = Math.min(MAX_RADIUS, client.options.getEffectiveRenderDistance());
        //? if >=1.21.2 {
        int bottom = level.getMinY(), top = level.getMaxY() + 1;
        //?} else {
        /*int bottom = level.getMinBuildHeight(), top = level.getMaxBuildHeight();
        *///?}
        Region old = region;
        if (old != null && old.seed == seed && old.x == x && old.z == z && old.radius == radius
                && old.bottom == bottom && old.top == top) return;

        region = new Region(seed, x, z, radius, bottom, top, buildWalls(seed, x, z, radius, bottom, top));
    }

    static List<Wall> buildWalls(long seed, int x, int z, int radius, int bottom, int top) {
        int size = 2 * radius + 1;
        boolean[][] slime = new boolean[size][size];
        List<Wall> walls = new ArrayList<>();
        for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
            int cx = x + i - radius, cz = z + j - radius;
            if (WorldgenRandom.seedSlimeChunk(cx, cz, seed, 987234911L).nextInt(10) != 0) continue;
            slime[i][j] = true;
            int west = cx * 16, north = cz * 16;
            // Previously visited neighbors already supplied any shared boundary.
            if (i == 0 || !slime[i - 1][j]) walls.add(wall(west, north, west, north + 16, bottom, top));
            if (j == 0 || !slime[i][j - 1]) walls.add(wall(west, north, west + 16, north, bottom, top));
            walls.add(wall(west + 16, north, west + 16, north + 16, bottom, top));
            walls.add(wall(west, north + 16, west + 16, north + 16, bottom, top));
        }
        return List.copyOf(walls);
    }

    private static Wall wall(int x, int z, int endX, int endZ, int bottom, int top) {
        var a = new Vec3(x, bottom, z);
        var c = new Vec3(endX, top, endZ);
        return new Wall(a, new Vec3(endX, bottom, endZ), c, new Vec3(x, top, z), new AABB(a, c).inflate(0.01));
    }

    //? if >=1.21.11 {
    private static final GizmoStyle STYLE = GizmoStyle.strokeAndFill(GREY, 1.0f, GREEN);

    public static void render(Vec3 eye, Frustum frustum) {
        Region current = region;
        if (current == null) return;
        for (Wall w : current.walls) {
            if (!frustum.isVisible(w.bounds)) continue;
            // Face the camera even when the renderer culls back faces.
            boolean reverse = w.a.x == w.b.x ? eye.x > w.a.x : eye.z < w.a.z;
            Gizmos.rect(w.a, reverse ? w.d : w.b, w.c, reverse ? w.b : w.d, STYLE);
        }
    }
    //?} else {
    /*public static void render(Vec3 eye, Frustum frustum, PoseStack.Pose pose) {
        Region current = region;
        if (current == null) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var quads = buffers.getBuffer(XRayRenderTypes.SLIME_WALLS);
        Matrix4f matrix = new Matrix4f();
        for (Wall w : current.walls) {
            if (!frustum.isVisible(w.bounds)) continue;
            matrix.set(pose.pose()).translate((float)(w.a.x - eye.x), (float)(w.a.y - eye.y), (float)(w.a.z - eye.z));
            if (w.a.x == w.b.x) matrix.rotateY(-(float)Math.PI / 2);
            LineBuffers.quad(quads, matrix, 0, 0, 16, current.top - current.bottom, GREEN);
        }
        buffers.endBatch(XRayRenderTypes.SLIME_WALLS);
        var lines = buffers.getBuffer(XRayRenderTypes.SLIME_EDGES);
        for (Wall w : current.walls) {
            if (!frustum.isVisible(w.bounds)) continue;
            Vec3 a = w.a.subtract(eye), b = w.b.subtract(eye), c = w.c.subtract(eye), d = w.d.subtract(eye);
            LineBuffers.line(lines, pose, a, b, .60f, .60f, .60f, .52f);
            LineBuffers.line(lines, pose, b, c, .60f, .60f, .60f, .52f);
            LineBuffers.line(lines, pose, c, d, .60f, .60f, .60f, .52f);
            LineBuffers.line(lines, pose, d, a, .60f, .60f, .60f, .52f);
        }
        buffers.endBatch(XRayRenderTypes.SLIME_EDGES);
    }
    *///?}
}
