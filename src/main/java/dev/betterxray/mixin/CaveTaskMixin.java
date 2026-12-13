package dev.betterxray.mixin;

//? if <26.1 {
/*import dev.betterxray.render.XRayState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 26.x already scopes the task in FluidOrderMixin.
//? if >=1.21 {
@Mixin(net.minecraft.client.renderer.chunk.SectionCompiler.class)
//?} else
/^@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$RebuildTask")^/
public abstract class CaveTaskMixin {
    //? if neoforge && >=1.21.11 {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    //?} else if neoforge {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    //?} else
    /^private static final String COMPILE = "compile";^/

    @Inject(method = COMPILE, at = @At("HEAD"))
    private void xray$beginCave(CallbackInfoReturnable<?> cir) { XRayState.beginCompile(); }

    @Inject(method = COMPILE, at = @At("RETURN"))
    private void xray$endCave(CallbackInfoReturnable<?> cir) { XRayState.endCompile(); }
}
*///?}
