package dev.betterxray.compat.sodium;

//? if >=1.21.11 {
import dev.betterxray.compat.IrisCompat;
import dev.betterxray.compat.Mc;
import dev.betterxray.render.XRayState;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.*;
import net.caffeinemc.mods.sodium.client.render.model.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockRenderer.class)
public abstract class SodiumBlockMixin extends AbstractBlockRenderContext {
    /** Cave-Find: the quad in processQuad faces underground air; one renderer per meshing thread. */
    @Unique private boolean xray$cave;
    /** The block of the quad in processQuad is selected; decided once per quad at its head. */
    @Unique private boolean xray$selected;

    // One meshing task per prepare/release: scope of the Cave-Find cache (XRayState.beginCompile).
    @Inject(method = "prepare", at = @At("HEAD"), remap = false)
    private void xray$beginTask(CallbackInfo ci) { XRayState.beginCompile(); }
    @Inject(method = "release", at = @At("HEAD"), remap = false)
    private void xray$endTask(CallbackInfo ci) { XRayState.endCompile(); }

    // The target has no Minecraft types, so it needs no remapping on obfuscated versions.
    @ModifyArg(method = "processQuad", index = 2, at = @At(value = "INVOKE",
        target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderer;bufferQuad(Lnet/caffeinemc/mods/sodium/client/render/model/MutableQuadViewImpl;[FLnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)V"))
    private Material xray$material(Material original) {
        return XRayState.enabled() && !xray$selected && !xray$cave ? DefaultMaterials.TRANSLUCENT : original;
    }
    @Inject(method = "processQuad", at = @At("HEAD"), cancellable = true)
    private void xray$hide(MutableQuadViewImpl quad, CallbackInfo ci) {
        xray$selected = XRayState.selected(state);
        xray$cave = !xray$selected
            && XRayState.caveFace(level, pos, quad.getCullFace() != null ? quad.getCullFace() : quad.getNominalFace());
        if (!xray$selected && !xray$cave && XRayState.hideTerrain()) ci.cancel();
    }
    @Inject(method = "bufferQuad", at = @At("HEAD"))
    private void xray$quad(MutableQuadViewImpl quad, float[] brightness, Material material, CallbackInfo ci) {
        if (!XRayState.enabled()) return;
        // Experimental shader opacity patch: the faint quad's opacity travels in Iris' block ID bits.
        if (XRayState.faintEncoded() && !xray$selected && !xray$cave) IrisCompat.beginFaintQuad(XRayState.terrainOpacity());
        if (xray$selected || xray$cave) {
            // Full light; the AO/directional shade stays (raised less on cave walls, so they keep their shape).
            float min = xray$selected ? XRayState.SELECTED_MIN_BRIGHTNESS : XRayState.CAVE_MIN_BRIGHTNESS;
            for (int i = 0; i < 4; i++) {
                quad.setLight(i, Mc.FULL_BRIGHT);
                quad.setColor(i, quad.baseColor(i) | 0xff000000);
                brightness[i] = Math.max(brightness[i], min);
            }
        } else {
            for (int i = 0; i < 4; i++) quad.setColor(i, XRayState.terrainAlpha(quad.baseColor(i)));
        }
    }
    @Inject(method = "bufferQuad", at = @At("RETURN"))
    private void xray$quadEnd(MutableQuadViewImpl quad, float[] brightness, Material material, CallbackInfo ci) {
        // Fluids and other blocks encoded later on this thread must not inherit the faint bits.
        IrisCompat.endQuad();
    }
}
//?} else if >=1.21 {
/*import dev.betterxray.compat.Mc;
import dev.betterxray.render.XRayState;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.DefaultMaterials;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.frapi.render.AbstractBlockRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Sodium 0.8.13 (1.21.1): deselected quads go to the translucent material with the configured
// vertex alpha; selected quads get full light and at least 80 % directional brightness. Cave-Find
// quads (toward underground air) keep their material, opaque with full light.
@Mixin(value = BlockRenderer.class, remap = false)
public abstract class SodiumBlockMixin extends AbstractBlockRenderContext {
    /^* Cave-Find: the quad in processQuad faces underground air; one renderer per meshing thread. ^/
    @Unique private boolean xray$cave;
    /^* The block of the quad in processQuad is selected; decided once per quad at its head. ^/
    @Unique private boolean xray$selected;

    // One meshing task per prepare/release: scope of the Cave-Find cache (XRayState.beginCompile).
    @Inject(method = "prepare", at = @At("HEAD"), remap = false)
    private void xray$beginTask(CallbackInfo ci) { XRayState.beginCompile(); }
    @Inject(method = "release", at = @At("HEAD"), remap = false)
    private void xray$endTask(CallbackInfo ci) { XRayState.endCompile(); }

    @Inject(method = "processQuad", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$hide(MutableQuadViewImpl quad, CallbackInfo ci) {
        xray$selected = XRayState.selected(state);
        xray$cave = !xray$selected
            && XRayState.caveFace(level, pos, quad.cullFace() != null ? quad.cullFace() : quad.nominalFace());
        if (!xray$selected && !xray$cave && XRayState.hideTerrain()) ci.cancel();
    }

    @ModifyArg(method = "processQuad", remap = false, index = 2, at = @At(value = "INVOKE", remap = false,
        target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderer;bufferQuad(Lnet/caffeinemc/mods/sodium/client/render/frapi/mesh/MutableQuadViewImpl;[FLnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)V"))
    private Material xray$material(Material original) {
        return XRayState.enabled() && !xray$selected && !xray$cave ? DefaultMaterials.TRANSLUCENT : original;
    }

    @Inject(method = "bufferQuad", at = @At("HEAD"), remap = false)
    private void xray$quad(MutableQuadViewImpl quad, float[] brightness, Material material, CallbackInfo ci) {
        if (!XRayState.enabled()) return;
        if (xray$selected || xray$cave) {
            // Cave walls keep more of their shade so their shape stays readable.
            float min = xray$selected ? XRayState.SELECTED_MIN_BRIGHTNESS : XRayState.CAVE_MIN_BRIGHTNESS;
            for (int i = 0; i < 4; i++) {
                quad.lightmap(i, Mc.FULL_BRIGHT);
                quad.color(i, quad.color(i) | 0xff000000);
                brightness[i] = Math.max(brightness[i], min);
            }
        } else {
            for (int i = 0; i < 4; i++) quad.color(i, XRayState.terrainAlpha(quad.color(i)));
        }
    }
}
*///?} else {
/*import dev.betterxray.compat.Mc;
import dev.betterxray.compat.SodiumTranslucency;
import dev.betterxray.render.XRayState;
import me.jellysquid.mods.sodium.client.model.light.data.QuadLightData;
import me.jellysquid.mods.sodium.client.model.quad.BakedQuadView;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import me.jellysquid.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.material.DefaultMaterials;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.material.Material;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Sodium 0.5.13 (1.20.1): deselected blocks go to the translucent material with the configured
// opacity (applied by SodiumVertexMixin), selected blocks get full light, all faces and at least
// 80 % directional brightness. Methods are selected by name only, so nothing needs remapping.
// The material is chosen per block: a Cave-Find block (bordering underground air) keeps its own
// material and writes only its faces toward that air, opaque with full light.
@Mixin(value = BlockRenderer.class, remap = false)
public abstract class SodiumBlockMixin {
    /^* Cave-Find: the block in renderModel borders underground air; one renderer per meshing thread. ^/
    @Unique private boolean xray$cave;

    @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$begin(BlockRenderContext ctx, ChunkBuildBuffers buffers, CallbackInfo ci) {
        boolean xrayed = XRayState.enabled() && !XRayState.selected(ctx.state());
        xray$cave = xrayed && XRayState.caveBlock(ctx.world(), ctx.pos());
        if (xrayed && !xray$cave && XRayState.hideTerrain()) ci.cancel();
        else SodiumTranslucency.begin(xrayed && !xray$cave ? XRayState.terrainOpacity() : 1f);
    }

    @Inject(method = "renderModel", at = @At("RETURN"), remap = false)
    private void xray$end(BlockRenderContext ctx, ChunkBuildBuffers buffers, CallbackInfo ci) {
        SodiumTranslucency.end();
    }

    @ModifyVariable(method = "renderModel", at = @At("STORE"), ordinal = 0, remap = false)
    private Material xray$material(Material original, BlockRenderContext ctx, ChunkBuildBuffers buffers) {
        return XRayState.enabled() && !XRayState.selected(ctx.state()) && !xray$cave ? DefaultMaterials.TRANSLUCENT : original;
    }

    @Inject(method = "isFaceVisible", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$faces(BlockRenderContext ctx, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (XRayState.selected(ctx.state()) && XRayState.keepCulledFace(ctx.world(), ctx.pos(), face)) cir.setReturnValue(true);
    }

    @Inject(method = "writeGeometry", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$light(BlockRenderContext ctx, ChunkModelBuilder builder, Vec3 offset, Material material,
                            BakedQuadView quad, int[] colors, QuadLightData light, CallbackInfo ci) {
        if (!XRayState.enabled()) return;
        float min;
        if (XRayState.selected(ctx.state())) min = XRayState.SELECTED_MIN_BRIGHTNESS;
        else if (xray$cave) {
            // Faces of a cave block that do not face underground air are not written at all.
            if (!XRayState.caveFace(ctx.world(), ctx.pos(), quad.getLightFace())) {
                ci.cancel();
                return;
            }
            min = XRayState.CAVE_MIN_BRIGHTNESS;
        } else return;
        for (int i = 0; i < 4; i++) {
            light.br[i] = Math.max(min, light.br[i]);
            light.lm[i] = Mc.FULL_BRIGHT;
        }
    }
}
*///?}
