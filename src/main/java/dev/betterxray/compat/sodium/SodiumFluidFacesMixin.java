package dev.betterxray.compat.sodium;

//? if >=26.1 {
import com.llamalad7.mixinextras.sugar.Local;
import dev.betterxray.render.XRayState;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DefaultFluidRenderer.class)
public abstract class SodiumFluidFacesMixin {
    /** World Y of the fluid block being meshed (writeQuad only gets the section-relative offset). */
    @Unique private int xray$blockY;

    // One renderer per meshing thread. The render parameters differ between 0.9 releases (26.4 adds
    // the FluidModel), so the block position is captured via @Local (first BlockPos argument).
    @Inject(method = "render", at = @At("HEAD"))
    private void xray$block(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) BlockPos pos) {
        xray$blockY = pos.getY();
    }

    /**
     * The unsorted translucent pass (SodiumSortMixin, SodiumMeshOrderMixin) draws a section's quads
     * bucket by bucket: POS_X, POS_Y, POS_Z, NEG_X, NEG_Y, NEG_Z, UNASSIGNED. A flat water surface (POS_Y)
     * was then covered by the water's side and bottom faces along an underwater hill, so the surface
     * seemed missing above it and the water started at the floor. Surfaces at or below the camera go
     * to UNASSIGNED (never culled), drawn last: seen from above the surface lies on everything under
     * it. Surfaces above the camera stay early, behind the faces seen from below (as FluidOrderMixin
     * does for vanilla meshing). The camera height is the one at meshing time; sections are rebuilt
     * when X-Ray is toggled.
     */
    @ModifyVariable(method = "writeQuad", at = @At("HEAD"), argsOnly = true)
    private ModelQuadFacing xray$surfaceLast(ModelQuadFacing facing, @Local(argsOnly = true) Material material,
            @Local(argsOnly = true) boolean flip) {
        if (facing != ModelQuadFacing.POS_Y || flip || !material.isTranslucent() || !XRayState.enabled()) return facing;
        // Read on the meshing thread: a slightly stale height only matters right at the surface.
        var camera = Minecraft.getInstance().getCameraEntity();
        double cameraY = camera != null ? camera.getEyeY() : Double.MAX_VALUE;
        return cameraY >= xray$blockY + 1 ? ModelQuadFacing.UNASSIGNED : facing;
    }

    @Inject(method = "isFullBlockFluidSideVisible", at = @At("HEAD"), cancellable = true)
    private void xray$visible(BlockGetter view, BlockPos pos, Direction face, FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled()) return;
        BlockState neighbor = view.getBlockState(pos.relative(face));
        // 26.4 removed Fluid.isSame; FluidState.is(Fluid) compares the same way (source and flowing match).
        //? if >=26.4 {
        /*if (!XRayState.selected(neighbor)) cir.setReturnValue(!neighbor.getFluidState().is(fluid.getType()));
        *///?} else {
        if (!XRayState.selected(neighbor)) cir.setReturnValue(!neighbor.getFluidState().getType().isSame(fluid.getType()));
        //?}
    }
    // Sodium 0.9.3 folded the (own, neighbor, face, height) overload into this one; both 0.9.2 and 0.9.3 have it.
    @Inject(method = "isFluidSideExposed(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;F)Z", at = @At("HEAD"), cancellable = true)
    private void xray$exposed(BlockAndTintGetter view, BlockState own, BlockPos neighborPos, Direction face, float height,
            CallbackInfoReturnable<Boolean> cir) {
        if (XRayState.enabled() && !XRayState.selected(view.getBlockState(neighborPos))) cir.setReturnValue(height > 0);
    }
}
//?} else if >=1.21.11 {
/*import dev.betterxray.render.XRayState;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer;
import net.minecraft.core.*;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DefaultFluidRenderer.class)
public abstract class SodiumFluidFacesMixin {
    @Inject(method = "isFullBlockFluidSideVisible", at = @At("HEAD"), cancellable = true)
    private void xray$visible(BlockGetter view, BlockPos pos, Direction face, FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled()) return;
        BlockPos neighborPos = pos.relative(face);
        BlockState neighbor = view.getBlockState(neighborPos);
        if (view instanceof BlockAndTintGetter level && xray$opaqueCaveWall(level, neighborPos, face)) return;
        if (!XRayState.selected(neighbor)) cir.setReturnValue(!neighbor.getFluidState().getType().isSame(fluid.getType()));
    }
    // Sodium 0.8.15 removed the (own, neighbor, face, height) overload, like 0.9.3 did on 26.x.
    @Inject(method = "isFluidSideExposed(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;F)Z", at = @At("HEAD"), cancellable = true)
    private void xray$exposed(BlockAndTintGetter view, BlockState own, BlockPos neighborPos, Direction face, float height,
            CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled() || xray$opaqueCaveWall(view, neighborPos, face)) return;
        if (!XRayState.selected(view.getBlockState(neighborPos))) cir.setReturnValue(height > 0);
    }
    /^*
     * Cave-Find: the neighbor's face toward the fluid is a cave face, drawn opaque (SodiumBlockMixin).
     * A forced fluid face would lie in the same plane and z-fight with it (flickering underground
     * water), so Sodium's own culling decides there.
     ^/
    @Unique
    private static boolean xray$opaqueCaveWall(BlockAndTintGetter level, BlockPos neighborPos, Direction face) {
        return XRayState.caveFind() && !XRayState.selected(level.getBlockState(neighborPos))
            && XRayState.caveFace(level, neighborPos, face.getOpposite());
    }
}
*///?} else if >=1.21 {
/*import dev.betterxray.render.XRayState;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Sodium 0.8.13 (1.21.1): fluid faces next to deselected blocks stay visible.
@Mixin(value = DefaultFluidRenderer.class, remap = false)
public abstract class SodiumFluidFacesMixin {
    @Inject(method = "isFullBlockFluidOccluded", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$occluded(BlockAndTintGetter world, BlockPos pos, Direction dir, BlockState own, FluidState fluid,
                               CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled()) return;
        BlockState neighbor = world.getBlockState(pos.relative(dir));
        if (!XRayState.selected(neighbor)) cir.setReturnValue(neighbor.getFluidState().getType().isSame(fluid.getType()));
    }

    @Inject(method = "isSideExposed", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$exposed(BlockAndTintGetter world, int x, int y, int z, Direction dir, float height,
                              CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled()) return;
        BlockState neighbor = world.getBlockState(new BlockPos(x + dir.getStepX(), y + dir.getStepY(), z + dir.getStepZ()));
        if (!XRayState.selected(neighbor)) cir.setReturnValue(height > 0);
    }
}
*///?} else {
/*import dev.betterxray.render.XRayState;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Sodium 0.5.13 (1.20.1): fluid faces next to deselected blocks stay visible.
@Mixin(value = FluidRenderer.class, remap = false)
public abstract class SodiumFluidFacesMixin {
    @Inject(method = "isFluidOccluded", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$occluded(BlockAndTintGetter world, int x, int y, int z, Direction dir, Fluid fluid,
                               CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled()) return;
        BlockState neighbor = world.getBlockState(new BlockPos(x + dir.getStepX(), y + dir.getStepY(), z + dir.getStepZ()));
        if (!XRayState.selected(neighbor)) cir.setReturnValue(neighbor.getFluidState().getType().isSame(fluid));
    }

    @Inject(method = "isSideExposed", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$exposed(BlockAndTintGetter world, int x, int y, int z, Direction dir, float height,
                              CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled()) return;
        BlockState neighbor = world.getBlockState(new BlockPos(x + dir.getStepX(), y + dir.getStepY(), z + dir.getStepZ()));
        if (!XRayState.selected(neighbor)) cir.setReturnValue(height > 0);
    }
}
*///?}
