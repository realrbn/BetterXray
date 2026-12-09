package dev.betterxray.render;

//? if fabric && >=26.4 {
/*import dev.betterxray.compat.IrisCompat;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.client.renderer.rendertype.RenderType;

/^*
 * Fabric 26.4 with Iris 1.12: always-on-top gizmo lines are drawn without depth test while a shader
 * pack is active (compat/iris/IrisGizmoSubmitMixin, IrisGizmoLinesMixin). Groups are submitted and
 * built on the render thread, one build per submitted group per frame.
 ^/
public final class OnTopGizmos {
    private static final Set<Object> ON_TOP = Collections.newSetFromMap(new IdentityHashMap<>());
    private static boolean building;

    private OnTopGizmos() {}

    public static void mark(Object group) {
        // Groups are new every frame; a frame that is never prepared must not keep its groups.
        if (ON_TOP.size() > 32) ON_TOP.clear();
        ON_TOP.add(group);
    }

    public static void begin(Object group) { building = ON_TOP.remove(group) && IrisCompat.packInUse(); }
    public static void end() { building = false; }

    public static RenderType lines(RenderType type) { return building ? XRayPipelines.onTopLines(type) : type; }
}
*///?}
