package dev.betterxray.mixin;

//? if >=1.21.11 {
//? if >=26.3 && <26.4 {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?}
import dev.betterxray.render.XRayPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
//? if >=26.4 {
/*import net.minecraft.client.renderer.oit.OitStage;
import org.jspecify.annotations.Nullable;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSectionLayer.class)
public abstract class ChunkLayerMixin {
    @Inject(method = "pipeline", at = @At("RETURN"), cancellable = true)
    private void xray$pipeline(
        //? if >=26.4 {
        /*boolean multiDraw, boolean improvedFog, boolean cloudsInFog, boolean wireframe, @Nullable OitStage oitStage,
        boolean waterMask,
        *///?} else if >=26.3 {
        boolean multiDraw,
        //?}
        CallbackInfoReturnable<RenderPipeline> cir) {
        if ((Object)this != ChunkSectionLayer.TRANSLUCENT) return;
        //? if >=26.4 {
        /*// Improved transparency passes its stage here (26.3 had separate OIT pipelines, OitWireframeMixin).
        if (oitStage != null) { cir.setReturnValue(XRayPipelines.oitTerrain(cir.getReturnValue())); return; }
        *///?}
        cir.setReturnValue(XRayPipelines.translucent(cir.getReturnValue()));
    }
}
//?}
