package dev.betterxray.compat.iris;

// Iris 1.12 (Fabric 26.4+) only: always-on-top gizmo lines under a shader pack.
//? if fabric && >=26.4 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.betterxray.render.OnTopGizmos;
import java.util.List;
import net.minecraft.client.renderer.feature.GizmoFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/^*
 * Vanilla 26.4 draws always-on-top gizmos with the normal (depth-tested) line pipelines in a pass
 * that clears the depth buffer first. Iris 1.12 keeps the world depth in that pass while a shader
 * pack is active (MixinLevelRenderer.iris$keepMainDepth), so highlights, tracers and ESP boxes were
 * hidden behind terrain. Their lines get a copy of the pipeline without depth test instead
 * (XRayPipelines.onTopLines); without a shader pack nothing changes.
 ^/
@Mixin(GizmoFeatureRenderer.class)
public abstract class IrisGizmoLinesMixin {
    @WrapOperation(method = "buildGroup", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/feature/GizmoFeatureRenderer;buildLines(Ljava/util/List;Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lorg/joml/Matrix4fc;Z)V"))
    private void xray$onTopLines(GizmoFeatureRenderer self, List<DrawableGizmoPrimitives.Line> lines, CameraRenderState camera,
                                 Matrix4fc modelView, boolean opaque, Operation<Void> original,
                                 @Local GizmoFeatureRenderer.Submit submit) {
        OnTopGizmos.begin(submit.group());
        try { original.call(self, lines, camera, modelView, opaque); }
        finally { OnTopGizmos.end(); }
    }

    @ModifyArg(method = "buildLines", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/feature/GizmoFeatureRenderer;getVertexBuilder(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private RenderType xray$noDepthTest(RenderType type) {
        return OnTopGizmos.lines(type);
    }
}
*///?}
