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
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderChunkRenderer.class)
public abstract class SodiumPipelineMixin {
    @Shadow protected RenderPipeline activeProgram;

    /**
     * Every Sodium 0.9 release stores the pipeline of the pass in activeProgram at the end of begin,
     * but where it comes from changed: 0.9.2/0.9.3 call ShaderChunkRenderer.compileProgram(pass, OitStage),
     * 0.9.4 for 26.3 adds ShaderCompilationParameters, 0.9.4 for 26.4 moved it to the static
     * SodiumTerrainPipelines.compileProgram(ShaderCompilationParameters). The parameter list of begin
     * differs as well, so only the pass is captured via @Local.
     */
    @Inject(method = "begin", at = @At("TAIL"))
    private void xray$pipeline(CallbackInfo ci, @Local(argsOnly = true) TerrainRenderPass pass) {
        if (pass.isTranslucent() && activeProgram != null) activeProgram = XRayPipelines.translucent(activeProgram);
    }
}
//?}
