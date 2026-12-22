package dev.betterxray.mixin;

//? if >=26.1 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.betterxray.render.FluidOrder;
import dev.betterxray.render.XRayState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.ArrayList;
import java.util.List;

/**
 * The unsorted translucent layer (TranslucentSortMixin) is drawn in meshing order: z slices, bottom
 * to top. A water surface was then covered by the water's side faces along an underwater hill
 * meshed after it (farther along z), so the surface above the hill seemed to be missing and the
 * water started at the floor. While X-Ray is on, a section's fluids are meshed after its blocks, in
 * passes (FluidOrder): surfaces above the camera, all other fluid faces, surfaces below the camera.
 * Seen from above the water surface then lies on everything under it, seen from below behind it.
 * The camera height is the one at meshing time; sections are rebuilt when X-Ray is toggled.
 * NeoForge 26.x meshes in its five-argument compile overload (the four-argument one delegates), with the
 * same block loop; the deferred fluids are meshed before its layers are built (entrySet).
 */
@Mixin(SectionCompiler.class)
public abstract class FluidOrderMixin {
    //? if neoforge {
    /*private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    *///?} else
    private static final String COMPILE = "compile";

    private record Deferred(FluidRenderer renderer, BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output,
                            BlockState block, FluidState fluid, Operation<Void> original) {
        void run() { original.call(renderer, level, pos, output, block, fluid); }
    }

    // One section compile: scope of the Cave-Find cache (XRayState.beginCompile).
    @Inject(method = COMPILE, at = @At("HEAD"))
    private void xray$beginCompile(CallbackInfoReturnable<?> cir,
            @Local(argsOnly = true) SectionPos section) {
        XRayState.beginCompile(section);
    }

    @Inject(method = COMPILE, at = @At("RETURN"))
    private void xray$endCompile(CallbackInfoReturnable<?> cir) { XRayState.endCompile(); }

    @WrapOperation(method = COMPILE, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"))
    private void xray$defer(FluidRenderer renderer, BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output,
                            BlockState block, FluidState fluid, Operation<Void> original,
                            @Share("fluids") LocalRef<List<Deferred>> fluids) {
        if (!XRayState.enabled()) { original.call(renderer, level, pos, output, block, fluid); return; }
        if (fluids.get() == null) fluids.set(new ArrayList<>());
        fluids.get().add(new Deferred(renderer, level, pos.immutable(), output, block, fluid, original));
    }

    @Inject(method = COMPILE, at = @At(value = "INVOKE", target = "Ljava/util/Map;entrySet()Ljava/util/Set;", ordinal = 0))
    private void xray$fluids(CallbackInfoReturnable<?> cir, @Share("fluids") LocalRef<List<Deferred>> fluids) {
        List<Deferred> deferred = fluids.get();
        if (deferred == null) return;
        fluids.set(null);
        // Read on the meshing thread: a slightly stale height only matters right at the surface.
        var camera = Minecraft.getInstance().getCameraEntity();
        double cameraY = camera != null ? camera.getEyeY() : Double.MAX_VALUE;
        try {
            FluidOrder.phase(FluidOrder.TOP);
            for (Deferred fluid : deferred) if (cameraY < fluid.pos().getY() + 1) fluid.run();
            FluidOrder.phase(FluidOrder.SIDES);
            for (Deferred fluid : deferred) fluid.run();
            FluidOrder.phase(FluidOrder.TOP);
            for (Deferred fluid : deferred) if (cameraY >= fluid.pos().getY() + 1) fluid.run();
        } finally {
            FluidOrder.phase(FluidOrder.ALL);
        }
    }
}
//?}
