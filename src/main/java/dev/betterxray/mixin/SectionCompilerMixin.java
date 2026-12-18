package dev.betterxray.mixin;

//? if (!fabric && >=26.1) || (fabric && >=26.4) {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
//? if >=26.4 {
/^import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import dev.betterxray.render.FaintQuadBuffer;
^///?} else {
import com.mojang.blaze3d.vertex.BufferBuilder;
//?}
import dev.betterxray.compat.Mc;
import dev.betterxray.render.XRayState;
import java.util.Map;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/^*
 * NeoForge 26.x, Fabric 26.4 and Forge 26.x mesh chunk sections with the vanilla ModelBlockRenderer (Fabric before
 * 26.4 uses Indigo, see IndigoMixin; Fabric API 26.4 ships no renderer API/Indigo yet). Every block's
 * quads pass through a wrapped output after tint and shading: selected quads get full light and opaque
 * colors, deselected quads go into the translucent layer with the configured alpha (or are dropped at
 * 0 %). AO and face culling of selected blocks are handled in ModelBlockRendererMixin. NeoForge's
 * four-argument compile overload only delegates to the five-argument one; vanilla has only the former.
 ^/
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    //? if neoforge {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    //?} else
    /^private static final String COMPILE = "compile";^/

    //? if >=26.4 {
    /^@Shadow protected abstract SectionBufferBuilder getOrBeginLayer(Map<ChunkSectionLayer, SectionBufferBuilder> startedLayers,
        SectionBufferBuilderPack buffers, ChunkSectionLayer layer);
    ^///?} else {
    @Shadow protected abstract BufferBuilder getOrBeginLayer(Map<ChunkSectionLayer, BufferBuilder> startedLayers,
        SectionBufferBuilderPack buffers, ChunkSectionLayer layer);
    //?}

    // Early Forge 67 uses a ModelData overload. Forge 67.0.6 and 68 use the vanilla call again.
    //? if forge {
    /^private static final String TESSELATE = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;JLnet/minecraftforge/client/model/data/ModelData;)V";
    ^///?} else
    private static final String TESSELATE = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V";

    //? if forge && >=26.4 {
    /^@org.spongepowered.asm.mixin.injection.Group(name = "xrayBlockMesh", min = 1, max = 1)
    @WrapOperation(method = COMPILE, require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"))
    private void xray$vanillaMesh(ModelBlockRenderer renderer, BlockQuadOutput output, float x, float y, float z,
            BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed,
            Operation<Void> original, @Local Map<ChunkSectionLayer, SectionBufferBuilder> startedLayers,
            @Local(argsOnly = true) SectionBufferBuilderPack builders) {
        BlockQuadOutput wrapped = xray$wrapOutput(output, level, pos, state, startedLayers, builders);
        if (wrapped != null) original.call(renderer, wrapped, x, y, z, level, pos, state, model, seed);
    }

    @org.spongepowered.asm.mixin.injection.Group(name = "xrayBlockMesh", min = 1, max = 1)
    @WrapOperation(method = COMPILE, require = 0, at = @At(value = "INVOKE", target = TESSELATE))
    ^///?} else
    @WrapOperation(method = COMPILE, at = @At(value = "INVOKE", target = TESSELATE))
    private void xray$tesselate(ModelBlockRenderer renderer, BlockQuadOutput output, float x, float y, float z,
            BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed,
            //? if forge
            //net.minecraftforge.client.model.data.ModelData modelData,
            Operation<Void> original,
            //? if forge && >=26.4 {
            /^// Forge's section model data map is the first Map local.
            @Local(ordinal = 1) Map<ChunkSectionLayer, SectionBufferBuilder> startedLayers,
            ^///?} else if forge {
            /^@Local(ordinal = 1) Map<ChunkSectionLayer, BufferBuilder> startedLayers,
            ^///?} else if >=26.4 {
            /^@Local Map<ChunkSectionLayer, SectionBufferBuilder> startedLayers,
            ^///?} else {
            @Local Map<ChunkSectionLayer, BufferBuilder> startedLayers,
            //?}
            @Local(argsOnly = true) SectionBufferBuilderPack builders) {
        //? if forge && >=26.4 {
        /^BlockQuadOutput result = xray$wrapOutput(output, level, pos, state, startedLayers, builders);
        if (result != null) original.call(renderer, result, x, y, z, level, pos, state, model, seed, modelData);
    }

    private BlockQuadOutput xray$wrapOutput(BlockQuadOutput output, BlockAndTintGetter level, BlockPos pos,
            BlockState state, Map<ChunkSectionLayer, SectionBufferBuilder> startedLayers, SectionBufferBuilderPack builders) {
        ^///?}
        BlockQuadOutput wrapped;
        if (!XRayState.enabled()) {
            wrapped = output;
        } else if (XRayState.selected(state)) {
            wrapped = (qx, qy, qz, quad, instance) -> {
                //? if >=26.4 {
                /^instance.setColor(instance.getColor() | 0xff000000);
                ^///?} else {
                for (int i = 0; i < 4; i++) instance.setColor(i, instance.getColor(i) | 0xff000000);
                //?}
                instance.setLightCoords(Mc.FULL_BRIGHT);
                output.put(qx, qy, qz, quad, instance);
            };
        } else if (XRayState.caveFind() || !XRayState.hideTerrain()) {
            boolean hide = XRayState.hideTerrain();
            wrapped = (qx, qy, qz, quad, instance) -> {
                if (XRayState.caveFace(level, pos, quad.direction())) {
                    // Cave-Find: walls of underground air keep their layer, opaque and fully lit
                    // (the AO shade in the vertex colors stays).
                    //? if >=26.4 {
                    /^instance.setColor(instance.getColor() | 0xff000000);
                    ^///?} else {
                    for (int i = 0; i < 4; i++) instance.setColor(i, instance.getColor(i) | 0xff000000);
                    //?}
                    instance.setLightCoords(Mc.FULL_BRIGHT);
                    output.put(qx, qy, qz, quad, instance);
                    return;
                }
                if (hide) return;
                //? if >=26.4 {
                /^instance.setColor(XRayState.terrainAlpha(instance.getColor()));
                ^///?} else {
                for (int i = 0; i < 4; i++) instance.setColor(i, XRayState.terrainAlpha(instance.getColor(i)));
                //?}
                //? if (fabric || forge) && >=26.4 {
                /^// Fabric/Forge 26.4 vertex data has no alpha: the transparency rides in the packed position (FaintQuadBuffer).
                SectionBufferBuilder translucent = getOrBeginLayer(startedLayers, builders, ChunkSectionLayer.TRANSLUCENT);
                FaintQuadBuffer buffer = (FaintQuadBuffer)translucent;
                buffer.xray$setTransparency(255 - (XRayState.terrainAlpha(0xff000000) >>> 24));
                try {
                    translucent.addQuad(qx, qy, qz, quad, instance);
                } finally {
                    buffer.xray$setTransparency(0);
                }
                ^///?} else if >=26.4 {
                /^// NeoForge 26.4 keeps the tint alpha in the vertex data (SectionBufferBuilder patch) and its own
                // terrain.vsh reads it: no FaintQuadBuffer or TerrainShaderPatch needed.
                getOrBeginLayer(startedLayers, builders, ChunkSectionLayer.TRANSLUCENT).addQuad(qx, qy, qz, quad, instance);
                ^///?} else {
                getOrBeginLayer(startedLayers, builders, ChunkSectionLayer.TRANSLUCENT).putBlockBakedQuad(qx, qy, qz, quad, instance);
                //?}
            };
        } else {
            //? if forge && >=26.4 {
            /^return null;
        }
        return wrapped;
        ^///?} else {
            return;
        }
        //? if forge {
        /^original.call(renderer, wrapped, x, y, z, level, pos, state, model, seed, modelData);
        ^///?} else
        original.call(renderer, wrapped, x, y, z, level, pos, state, model, seed);
        //?}
    }
}
*///?} else if neoforge && >=1.21.11 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.betterxray.render.XRayState;
import dev.betterxray.render.XRayVertexConsumer;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/^*
 * NeoForge meshes chunk sections with the vanilla block renderer (Fabric uses Indigo, see
 * IndigoMixin). Each block's buffer lookup is wrapped: selected blocks keep their layers, get full
 * light and all faces; deselected blocks are written into the translucent layer with the configured
 * alpha, or skipped at 0 %. NeoForge's four-argument compile overload only delegates here.
 ^/
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @WrapOperation(method = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/util/function/Function;ZLjava/util/List;)V"))
    private void xray$renderBatched(BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos, BlockAndTintGetter level,
                                    PoseStack pose, Function<ChunkSectionLayer, VertexConsumer> buffers, boolean cull,
                                    List<BlockModelPart> parts, Operation<Void> original) {
        if (!XRayState.enabled()) {
            original.call(dispatcher, state, pos, level, pose, buffers, cull, parts);
            return;
        }
        boolean selected = XRayState.selected(state);
        if (!selected && XRayState.caveFind()) {
            // Cave-Find: quads toward underground air stay in their layer, the rest goes faint (or is dropped).
            boolean hide = XRayState.hideTerrain();
            Function<ChunkSectionLayer, VertexConsumer> cave = layer -> XRayVertexConsumer.cave(buffers.apply(layer),
                hide ? null : buffers.apply(ChunkSectionLayer.TRANSLUCENT), level, pos);
            original.call(dispatcher, state, pos, level, pose, cave, cull, parts);
            return;
        }
        if (!selected && XRayState.hideTerrain()) return;
        Function<ChunkSectionLayer, VertexConsumer> xray = selected
            ? layer -> new XRayVertexConsumer(buffers.apply(layer), true)
            : layer -> new XRayVertexConsumer(buffers.apply(ChunkSectionLayer.TRANSLUCENT), false);
        original.call(dispatcher, state, pos, level, pose, xray, cull && !selected, parts);
    }
}
*///?} else if forge && >=1.21.11 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.betterxray.render.XRayState;
import dev.betterxray.render.XRayVertexConsumer;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// Forge 1.21.11 collects model parts per layer before calling renderBatched with a single buffer.
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @Shadow protected abstract BufferBuilder getOrBeginLayer(Map<ChunkSectionLayer, BufferBuilder> startedLayers,
        SectionBufferBuilderPack buffers, ChunkSectionLayer layer);

    @WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLjava/util/List;)V"))
    private void xray$renderBatched(BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos, BlockAndTintGetter level,
            PoseStack pose, VertexConsumer buffer, boolean cull, List<BlockModelPart> parts, Operation<Void> original,
            // Forge's model data map precedes the layer buffers.
            @Local(ordinal = 1) Map<ChunkSectionLayer, BufferBuilder> startedLayers,
            @Local(argsOnly = true) SectionBufferBuilderPack builders) {
        if (XRayState.enabled()) {
            if (XRayState.selected(state)) {
                buffer = new XRayVertexConsumer(buffer, true);
                cull = false;
            } else {
                boolean cave = XRayState.caveFind();
                boolean hide = XRayState.hideTerrain();
                if (hide && !cave) return;
                VertexConsumer faint = hide ? null : getOrBeginLayer(startedLayers, builders, ChunkSectionLayer.TRANSLUCENT);
                buffer = cave ? XRayVertexConsumer.cave(buffer, faint, level, pos) : new XRayVertexConsumer(faint, false);
            }
        }
        original.call(dispatcher, state, pos, level, pose, buffer, cull, parts);
    }
}
*///?} else if !fabric {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.betterxray.render.XRayState;
import dev.betterxray.render.XRayVertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
//? if neoforge {
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
//?} else {
/^import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.data.ModelData;
^///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/^*
 * NeoForge 1.21.1 and Forge mesh every MODEL block once per render type of its model with the vanilla
 * block renderer. Deselected blocks get the translucent layer only and are written with the
 * configured alpha (or skipped at 0 %); selected blocks keep their layers, get full light and all
 * faces. Cave-Find blocks (bordering underground air) keep their layers and write only the faces
 * toward that air. NeoForge's four-argument compile overload only delegates here.
 ^/
//? if >=1.20.5 {
@Mixin(net.minecraft.client.renderer.chunk.SectionCompiler.class)
//?} else
/^@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$RebuildTask")^/
public abstract class SectionCompilerMixin {
    //? if neoforge {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    //?} else
    /^private static final String COMPILE = "compile";^/

    // getRenderTypes and this renderBatched overload are (Neo)Forge methods: never remapped.
    //? if neoforge {
    private static final String RENDER_TYPES = "Lnet/minecraft/client/resources/model/BakedModel;getRenderTypes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;Lnet/neoforged/neoforge/client/model/data/ModelData;)Lnet/neoforged/neoforge/client/ChunkRenderTypeSet;";
    private static final String RENDER_BATCHED = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;Lnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V";
    //?} else {
    /^private static final String RENDER_TYPES = "Lnet/minecraft/client/resources/model/BakedModel;getRenderTypes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;Lnet/minecraftforge/client/model/data/ModelData;)Lnet/minecraftforge/client/ChunkRenderTypeSet;";
    private static final String RENDER_BATCHED = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;Lnet/minecraftforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V";
    ^///?}

    @WrapOperation(method = COMPILE, at = @At(value = "INVOKE", target = RENDER_TYPES, remap = false))
    private ChunkRenderTypeSet xray$layers(BakedModel model, BlockState state, RandomSource random, ModelData data,
                                           Operation<ChunkRenderTypeSet> original,
                                           @Local RenderChunkRegion region, @Local(ordinal = 2) BlockPos pos) {
        if (!XRayState.enabled() || XRayState.selected(state) || XRayState.caveBlock(region, pos))
            return original.call(model, state, random, data);
        return ChunkRenderTypeSet.of(RenderType.translucent());
    }

    @WrapOperation(method = COMPILE, at = @At(value = "INVOKE", target = RENDER_BATCHED, remap = false))
    private void xray$render(BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos, BlockAndTintGetter level,
                             PoseStack pose, VertexConsumer buffer, boolean cull, RandomSource random, ModelData data,
                             RenderType layer, Operation<Void> original) {
        if (!XRayState.enabled()) {
            original.call(dispatcher, state, pos, level, pose, buffer, cull, random, data, layer);
            return;
        }
        boolean selected = XRayState.selected(state);
        if (!selected && XRayState.caveBlock(level, pos)) {
            original.call(dispatcher, state, pos, level, pose, XRayVertexConsumer.cave(buffer, null, level, pos), cull,
                random, data, layer);
            return;
        }
        if (!selected && XRayState.hideTerrain()) return;
        VertexConsumer xray = new XRayVertexConsumer(buffer, selected);
        if (selected) {
            original.call(dispatcher, state, pos, level, pose, xray, false, random, data, layer);
            return;
        }
        // The translucent buffer receives the quads of every layer of the model: models that filter
        // their quads by layer still get their own layers as arguments.
        BakedModel model = dispatcher.getBlockModel(state);
        random.setSeed(state.getSeed(pos));
        for (RenderType own : model.getRenderTypes(state, random, data))
            original.call(dispatcher, state, pos, level, pose, xray, cull, random, data, own);
    }
}
*///?}
