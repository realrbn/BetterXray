package dev.betterxray.mixin;

//? if fabric && >=26.4 {
/*import dev.betterxray.compat.Mc;
import dev.betterxray.render.XRayState;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Fabric 26.4 with Indigo (Fabric API 0.169.1+): Indigo redirects SectionCompiler's block meshing here
// (one renderer per section compile). Like IndigoMixin on 26.1-26.3: selected quads get full light and
// opaque colors, deselected quads go into the translucent layer with the configured alpha, Cave-Find
// walls stay opaque. Fabric API's terrain shader (C_EXTENDED_TERRAIN_VERTEX_COLORS) multiplies the
// per-vertex color alpha in, so no shader patch is needed (TerrainShaderPatch is the vanilla path).
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainAltModelBlockRendererImpl")
public abstract class IndigoTerrainMixin {
    @Unique private boolean xray$cave;
    /^* The block of the quad being transformed is selected; decided once per quad at its head. ^/
    @Unique private boolean xray$selected;

    @Inject(method = "transform", at = @At("HEAD"), cancellable = true)
    private void xray$light(MutableQuadView quad, CallbackInfoReturnable<Boolean> cir) {
        xray$cave = false;
        xray$selected = false;
        if (!XRayState.enabled()) return;
        IndigoAccessor block = (IndigoAccessor)(Object)this;
        BlockState state = block.xray$blockState();
        xray$selected = XRayState.selected(state);
        if (xray$selected) {
            quad.ambientOcclusion(TriState.FALSE);
            quad.emissive(true);
        } else if (XRayState.caveFace(block.xray$level(), block.xray$pos(), quad.cullFace() != null ? quad.cullFace() : quad.nominalFace())) {
            // Full light, but ambient occlusion keeps the shape of the cave walls readable.
            xray$cave = true;
            quad.emissive(true);
        } else if (XRayState.hideTerrain()) {
            // Dropped anyway: skip its ambient occlusion, light and tint.
            cir.setReturnValue(false);
        }
    }
    @Inject(method = "transform", at = @At("RETURN"), cancellable = true)
    private void xray$quad(MutableQuadView quad, CallbackInfoReturnable<Boolean> cir) {
        if (!XRayState.enabled() || !cir.getReturnValueZ()) return;
        if (xray$selected) {
            for (int i = 0; i < 4; i++) {
                quad.lightmap(i, Mc.FULL_BRIGHT);
                quad.color(i, quad.color(i) | 0xff000000);
            }
        } else if (xray$cave) {
            // Cave walls keep their own layer and stay opaque.
            for (int i = 0; i < 4; i++) quad.color(i, quad.color(i) | 0xff000000);
        } else if (XRayState.hideTerrain()) {
            cir.setReturnValue(false);
        } else {
            quad.chunkLayer(ChunkSectionLayer.TRANSLUCENT);
            for (int i = 0; i < 4; i++) quad.color(i, XRayState.terrainAlpha(quad.color(i)));
        }
    }
}
*///?}
