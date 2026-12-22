package dev.betterxray.compat.sodium;

import dev.betterxray.render.XRayState;
//? if >=1.21 {
import net.caffeinemc.mods.sodium.client.world.cloned.ChunkRenderContext;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
//?} else {
/*import me.jellysquid.mods.sodium.client.world.cloned.ChunkRenderContext;
import me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
*///?}
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Scope both occlusion and geometry to the same section for the entire worker task.
@Mixin(value = ChunkBuilderMeshingTask.class, remap = false)
public abstract class SodiumCaveTaskMixin {
    @Shadow @Final private ChunkRenderContext renderContext;
    //? if >=1.21 {
    private static final String TASK = "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;";
    //?} else {
    /*private static final String TASK = "execute(Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lme/jellysquid/mods/sodium/client/util/task/CancellationToken;)Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;";
    *///?}

    @Inject(method = TASK, at = @At("HEAD"), remap = false)
    private void xray$beginCave(CallbackInfoReturnable<?> cir) { XRayState.beginCompile(renderContext.getOrigin()); }

    @Inject(method = TASK, at = @At("RETURN"), remap = false)
    private void xray$endCave(CallbackInfoReturnable<?> cir) { XRayState.endCompile(); }
}
