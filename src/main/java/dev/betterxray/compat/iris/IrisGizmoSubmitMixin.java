package dev.betterxray.compat.iris;

// Iris 1.12 (Fabric 26.4+) only: always-on-top gizmos under a shader pack (IrisGizmoLinesMixin).
//? if fabric && >=26.4 {
/*import dev.betterxray.render.OnTopGizmos;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* Remembers which gizmo groups go to the always-on-top phase (highlights, tracers, ESP boxes). ^/
@Mixin(SubmitNodeCollection.class)
public abstract class IrisGizmoSubmitMixin {
    @Inject(method = "submitGizmoPrimitives", at = @At("HEAD"))
    private void xray$markOnTop(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop, CallbackInfo ci) {
        if (onTop) OnTopGizmos.mark(group);
    }
}
*///?}
