package dev.betterxray.compat.sodium;

// Sodium 0.9 (26.x) only: 0.8 uses the vanilla VisGraph and has no alpha cutout on its translucent pass.
//? if >=26.1 {
import com.llamalad7.mixinextras.sugar.Local;
//? if >=26.3 && <26.4 {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?}
import dev.betterxray.render.XRayPipelines;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderChunkRenderer.class)
public abstract class SodiumPipelineMixin {
    /**
     * The parameter list of compileProgram differs between Sodium releases (0.9.2/0.9.3: pass, OitStage;
     * 0.9.4: pass, OitStage, ShaderCompilationParameters), so only the pass is captured via @Local.
     */
    @Inject(method = "compileProgram", at = @At("RETURN"), cancellable = true)
    private void xray$pipeline(CallbackInfoReturnable<RenderPipeline> cir, @Local(argsOnly = true) TerrainRenderPass pass) {
        if (pass.isTranslucent()) cir.setReturnValue(XRayPipelines.translucent(cir.getReturnValue()));
    }
}
//?}
