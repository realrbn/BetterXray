package dev.betterxray.render;

//? if (fabric || forge) && >=26.4 {
/*import dev.betterxray.XRayClient;
import dev.betterxray.compat.Mc;
import net.minecraft.resources.Identifier;

// Fabric 26.4: vanilla's terrain vertex shader ends every vertex color with alpha 1.0 (the vertex data
// has no alpha, see FaintQuadBuffer). Under the flag BETTERXRAY_VERTEX_ALPHA, set only on the X-Ray
// terrain pipelines (XRayPipelines), the alpha is 1 - transparency from the top byte of the packed position.
public final class TerrainShaderPatch {
    public static final String FLAG = TerrainShaderSource.FLAG;
    public static final Identifier VERTEX_SHADER = Mc.id("minecraft", "shaders/core/terrain.vsh");
    private static volatile boolean applied;

    private TerrainShaderPatch() {}

    // Whether the last loaded terrain shader could be patched (otherwise faint terrain is hidden, XRayState).
    public static boolean applied() { return applied; }

    public static String apply(String source) {
        String patched = TerrainShaderSource.patch(source);
        boolean success = !patched.equals(source);
        applied = success;
        XRayState.refresh();
        if (!success)
            XRayClient.LOGGER.warn("[XRay] Could not patch {} (changed by a resource pack?): faint X-Ray terrain is hidden", VERTEX_SHADER);
        return patched;
    }
}
*///?}
