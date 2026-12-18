package dev.betterxray.mixin;

//? if (!fabric && >=26.1) || (fabric && >=26.4) {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.betterxray.render.XRayState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^*
 * Vanilla block meshing on Forge 26.x, NeoForge 26.x and Fabric 26.4: selected blocks emit their culled faces
 * (enclosed ores stay complete) and skip ambient occlusion, which would darken them inside solid rock.
 ^/
@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
    // Only the implementing overload reads ambientOcclusion. Forge 67.0.6 and 68 dropped the ModelData overload.
    //? if forge && >=26.4 {
    /^private static final String TESSELATE = "tesselateBlock*";
    ^///?} else if forge {
    /^private static final String TESSELATE = "tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;JLnet/minecraftforge/client/model/data/ModelData;)V";
    ^///?} else
    private static final String TESSELATE = "tesselateBlock";

    @ModifyExpressionValue(method = TESSELATE,
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;ambientOcclusion:Z"))
    private boolean xray$ambientOcclusion(boolean original, @Local(argsOnly = true) BlockState state) {
        return original && !XRayState.selected(state);
    }

    //? if neoforge {
    @Inject(method = "shouldRenderFace(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z",
        at = @At("HEAD"), cancellable = true)
    private void xray$faces(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction direction,
            BlockPos neighborPos, CallbackInfoReturnable<Boolean> cir) {
        if (XRayState.selected(state) && XRayState.keepCulledFace(level, pos, direction)) cir.setReturnValue(true);
    }
    //?} else {
    /^// Vanilla passes only the neighbor position (a scratch position: not kept).
    @Inject(method = "shouldRenderFace(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z",
        at = @At("HEAD"), cancellable = true)
    private void xray$faces(BlockAndTintGetter level, BlockState state, Direction direction, BlockPos neighborPos,
            CallbackInfoReturnable<Boolean> cir) {
        if (XRayState.selected(state) && XRayState.keepCulledFace(level, neighborPos.relative(direction.getOpposite()), direction))
            cir.setReturnValue(true);
    }
    ^///?}
}
*///?}
