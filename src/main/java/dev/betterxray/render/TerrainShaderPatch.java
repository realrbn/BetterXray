package dev.betterxray.render;

//? if (fabric || forge) && >=26.4 {
/*import dev.betterxray.XRayClient;
import dev.betterxray.compat.Mc;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;

// Fabric 26.4: vanilla's terrain vertex shader ends every vertex color with alpha 1.0 (the vertex data
// has no alpha, see FaintQuadBuffer). Under the flag BETTERXRAY_VERTEX_ALPHA, set only on the X-Ray
// terrain pipelines (XRayPipelines), the alpha is 1 - transparency from the top byte of the packed position.
public final class TerrainShaderPatch {
    public static final String FLAG = "BETTERXRAY_VERTEX_ALPHA";
    public static final Identifier VERTEX_SHADER = Mc.id("minecraft", "shaders/core/terrain.vsh");
    private static final Pattern COLOR = Pattern.compile(
        "(vec4\\s+color\\s*=\\s*vec4\\(\\s*(unpackUnorm\\(\\s*colorPacked\\s*\\)\\.yzw\\s*\\*\\s*brightness)\\s*,\\s*1\\.0f?\\s*\\)\\s*;)");
    private static volatile boolean applied;

    private TerrainShaderPatch() {}

    // Whether the last loaded terrain shader could be patched (otherwise faint terrain is hidden, XRayState).
    public static boolean applied() { return applied; }

    public static String apply(String source) {
        Matcher matcher = COLOR.matcher(source);
        if (!matcher.find() || !source.contains("posPacked")) {
            applied = false;
            XRayState.refresh();
            XRayClient.LOGGER.warn("[XRay] Could not patch {} (changed by a resource pack?): faint X-Ray terrain is hidden", VERTEX_SHADER);
            return source;
        }
        applied = true;
        XRayState.refresh();
        String patched = "\n#ifdef " + FLAG + "\n"
            + "    vec4 color = vec4(" + matcher.group(2) + ", 1.0f - float((uint(posPacked) >> 24u) & 0xFFu) / 255.0f);\n"
            + "#else\n    " + matcher.group(1) + "\n#endif\n";
        return source.substring(0, matcher.start()) + patched + source.substring(matcher.end());
    }
}
*///?}
