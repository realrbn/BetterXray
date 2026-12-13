package dev.betterxray.compat.sodium;

//? if <1.21 {
/*import dev.betterxray.render.XRayState;
import me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Sodium 0.5 and Embeddium lack the newer BlockRenderer.prepare/release hooks.
@Mixin(value = ChunkBuilderMeshingTask.class, remap = false)
public abstract class SodiumCaveTaskMixin {
    private static final String TASK = "execute(Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lme/jellysquid/mods/sodium/client/util/task/CancellationToken;)Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;";

    @Inject(method = TASK, at = @At("HEAD"), remap = false)
    private void xray$beginCave(CallbackInfoReturnable<?> cir) { XRayState.beginCompile(); }

    @Inject(method = TASK, at = @At("RETURN"), remap = false)
    private void xray$endCave(CallbackInfoReturnable<?> cir) { XRayState.endCompile(); }
}
*///?}
