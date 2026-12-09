package dev.betterxray.compat.sodium;

// Sodium 0.9 (26.x): fixed bucket order of the unsorted translucent mesh while X-Ray is on.
//? if >=26.1 {
import com.llamalad7.mixinextras.sugar.Local;
import dev.betterxray.render.XRayState;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * createMesh(pass, visibleFaces, needsDirectionMixing, allowSliceReordering) lays out a section's
 * quads in per-facing slices. With slice reordering (opaque passes and the unsorted NONE type that
 * SodiumSortMixin forces while X-Ray is on) UNASSIGNED comes first, then the facings that faced the
 * camera at meshing time, then the others. Without it (Sodium's own path for STATIC_NORMAL_RELATIVE)
 * the slices follow the facing order and UNASSIGNED comes last. The translucent pass keeps that fixed
 * order while X-Ray is on, so the water surfaces that SodiumFluidFacesMixin moves to UNASSIGNED are drawn
 * after every other face of the section. The quads themselves are order-independent (AnyOrderData).
 */
@Mixin(ChunkBuildBuffers.class)
public abstract class SodiumMeshOrderMixin {
    @ModifyVariable(method = "createMesh", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean xray$fixedOrder(boolean allowSliceReordering, @Local(argsOnly = true) TerrainRenderPass pass) {
        return allowSliceReordering && !(pass.isTranslucent() && XRayState.enabled());
    }
}
//?}
