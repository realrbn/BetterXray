package dev.betterxray.mixin;

//? if <26.1 {
/*import com.llamalad7.mixinextras.sugar.Local;
import dev.betterxray.render.XRayState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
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

    //? if >=1.21 {
    @Inject(method = COMPILE, at = @At("HEAD"))
    private void xray$beginCave(CallbackInfoReturnable<?> cir,
            @Local(argsOnly = true) SectionPos section) {
        XRayState.beginCompile(section);
    }
    //?} else {
    /^@ModifyVariable(method = COMPILE, at = @At("STORE"), ordinal = 0)
    private BlockPos xray$origin(BlockPos origin) {
        XRayState.beginCompile(SectionPos.of(origin));
        return origin;
    }
    ^///?}

    @Inject(method = COMPILE, at = @At("RETURN"))
    private void xray$endCave(CallbackInfoReturnable<?> cir) { XRayState.endCompile(); }
}
*///?}
