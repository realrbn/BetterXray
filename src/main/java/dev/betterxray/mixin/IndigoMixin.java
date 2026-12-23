package dev.betterxray.mixin;

//? if fabric && >=26.1 && <26.4 {
import dev.betterxray.compat.Mc;
import dev.betterxray.render.XRayState;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.AltModelBlockRendererImpl")
public abstract class IndigoMixin {
    @Shadow private BlockState blockState;
    @Shadow private BlockAndTintGetter level;
    @Shadow private BlockPos pos;
    /** Cave-Find: the quad being transformed faces underground air (one renderer per meshing thread). */
    @Unique private boolean xray$cave;
    /** The block of the quad being transformed is selected; decided once per quad at its head. */
    @Unique private boolean xray$selected;

    @Inject(method = "transform", at = @At("HEAD"), cancellable = true)
    private void xray$light(MutableQuadView quad, CallbackInfoReturnable<Boolean> cir) {
        xray$cave = false;
        xray$selected = XRayState.selected(blockState);
        if (xray$selected) {
            quad.ambientOcclusion(TriState.FALSE);
            quad.emissive(true);
        } else if (XRayState.caveFace(level, pos, quad.cullFace() != null ? quad.cullFace() : quad.nominalFace())) {
            // Full light, but ambient occlusion keeps the shape of the cave walls readable.
            xray$cave = true;
            quad.emissive(true);
        } else if (XRayState.hideTerrain()) {
            // Dropped anyway: skip its ambient occlusion, light and tint.
            cir.setReturnValue(false);
        }
    }
    @Inject(method = "shouldCullFace", at = @At("HEAD"), cancellable = true)
    private void xray$faces(Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (XRayState.selected(blockState) && XRayState.keepCulledFace(level, pos, direction)) cir.setReturnValue(false);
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
//?} else if fabric && >=26.4 {
/*import dev.betterxray.render.XRayState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Fabric 26.4 with Indigo (Fabric API 0.169.1+): face culling of selected blocks. Terrain quads are
// transformed in the subclass TerrainAltModelBlockRendererImpl (IndigoTerrainMixin, IndigoAccessor).
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.AltModelBlockRendererImpl")
public abstract class IndigoMixin {
    @Shadow BlockState blockState;
    @Shadow BlockAndTintGetter level;
    @Shadow BlockPos pos;

    @Inject(method = "shouldCullFace", at = @At("HEAD"), cancellable = true)
    private void xray$faces(Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (direction != null && XRayState.selected(blockState) && XRayState.keepCulledFace(level, pos, direction)) cir.setReturnValue(false);
    }
}
*///?} else if fabric && >=1.21.11 && <26.1 {
/*import dev.betterxray.render.XRayState;
import net.fabricmc.fabric.api.util.TriState;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.MutableQuadViewImpl;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.BlockRenderInfo;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainRenderContext;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Indigo meshes every MODEL-shaped block of a chunk section here (vanilla models included).
// Changes at the start of bufferQuad flow through tint, shading and the layer selection.
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractTerrainRenderContext", remap = false)
public abstract class IndigoMixin {
    @Shadow(remap = false) @Final protected BlockRenderInfo blockInfo;

    @Inject(method = "bufferQuad(Lnet/fabricmc/fabric/impl/client/indigo/renderer/mesh/MutableQuadViewImpl;)V",
        at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$quad(MutableQuadViewImpl quad, CallbackInfo ci) {
        if (!XRayState.enabled() || !((Object)this instanceof TerrainRenderContext)) return;
        BlockState state = blockInfo.blockState;
        if (XRayState.selected(state)) {
            // Full light (emissive) without ambient occlusion keeps enclosed ores visible.
            quad.ambientOcclusion(TriState.FALSE);
            quad.emissive(true);
            for (int i = 0; i < 4; i++) quad.color(i, quad.color(i) | 0xff000000);
        } else if (XRayState.caveFace(blockInfo.blockView, blockInfo.blockPos,
                quad.cullFace() != null ? quad.cullFace() : quad.nominalFace())) {
            // Cave-Find: walls of underground air keep their layer, stay opaque and get full light;
            // ambient occlusion keeps their shape readable.
            quad.emissive(true);
            for (int i = 0; i < 4; i++) quad.color(i, quad.color(i) | 0xff000000);
        } else if (XRayState.hideTerrain()) {
            ci.cancel();
        } else {
            quad.renderLayer(ChunkSectionLayer.TRANSLUCENT);
            for (int i = 0; i < 4; i++) quad.color(i, XRayState.terrainAlpha(quad.color(i)));
        }
    }
}
*///?} else if fabric && <1.21.11 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.betterxray.render.XRayState;
import dev.betterxray.render.XRayVertexConsumer;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.MutableQuadViewImpl;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractBlockRenderContext;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.BlockRenderInfo;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Before 1.21.11 Indigo meshes every MODEL-shaped block by default ("always-tesselate-blocks"),
// vanilla models included; in its compatibility mode vanilla models fall back to
// ModelRendererMixin. Selected blocks lose ambient occlusion and become emissive (full light).
// Cave-Find faces (decided per quad) keep their layer and ambient occlusion and become emissive.
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.render.AbstractBlockRenderContext", remap = false)
public abstract class IndigoMixin {
    @Shadow(remap = false) @Final protected BlockRenderInfo blockInfo;
    /^* Cave-Find: the quad in renderQuad faces underground air (one context per meshing thread). ^/
    @Unique private boolean xray$cave;
    /^* The quad in renderQuad belongs to a selected terrain block; decided once per quad at its head. ^/
    @Unique private boolean xray$selected;

    private boolean xray$terrain() {
        return XRayState.enabled() && (Object)this instanceof TerrainRenderContext && blockInfo.blockState != null;
    }

    @Inject(method = "renderQuad", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$hide(CallbackInfo ci, @Local(argsOnly = true) MutableQuadViewImpl quad) {
        boolean terrain = xray$terrain();
        xray$selected = terrain && XRayState.selected(blockInfo.blockState);
        boolean deselected = terrain && !xray$selected;
        xray$cave = deselected && XRayState.caveFace(blockInfo.blockView, blockInfo.blockPos,
            quad.cullFace() != null ? quad.cullFace() : quad.nominalFace());
        if (deselected && !xray$cave && XRayState.hideTerrain()) ci.cancel();
    }

    @Inject(method = "isFaceCulled", at = @At("HEAD"), cancellable = true, remap = false)
    private void xray$faces(Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (xray$terrain() && XRayState.selected(blockInfo.blockState)
            && XRayState.keepCulledFace(blockInfo.blockView, blockInfo.blockPos, face)) cir.setReturnValue(false);
    }

    private static final String SHADE = "Lnet/fabricmc/fabric/impl/client/indigo/renderer/render/AbstractBlockRenderContext;shadeQuad(Lnet/fabricmc/fabric/impl/client/indigo/renderer/mesh/MutableQuadViewImpl;ZZZ)V";
    // shadeQuad(quad, ao, emissive, vanillaShade) since 1.21; shadeQuad(quad, isVanilla, ao, emissive) on 1.20.1.
    //? if >=1.21 {
    private static final int AO_ARG = 1, EMISSIVE_ARG = 2;
    //?} else
    /^private static final int AO_ARG = 2, EMISSIVE_ARG = 3;^/

    @ModifyArg(method = "renderQuad", remap = false, index = AO_ARG, at = @At(value = "INVOKE", target = SHADE, remap = false))
    private boolean xray$noAo(boolean ao) {
        return ao && !xray$selected;
    }

    @ModifyArg(method = "renderQuad", remap = false, index = EMISSIVE_ARG, at = @At(value = "INVOKE", target = SHADE, remap = false))
    private boolean xray$emissive(boolean emissive) {
        return emissive || xray$cave || xray$selected;
    }

    @WrapOperation(method = "renderQuad", remap = false, at = @At(value = "INVOKE", remap = true,
        target = "Lnet/fabricmc/fabric/impl/client/indigo/renderer/render/AbstractBlockRenderContext;getVertexConsumer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer xray$buffer(AbstractBlockRenderContext self, RenderType layer,
                                       Operation<VertexConsumer> original) {
        if (!xray$terrain()) return original.call(self, layer);
        if (xray$cave) return new XRayVertexConsumer(original.call(self, layer), true);
        VertexConsumer buffer = original.call(self, xray$selected ? layer : RenderType.translucent());
        return new XRayVertexConsumer(buffer, xray$selected);
    }
}
*///?}
