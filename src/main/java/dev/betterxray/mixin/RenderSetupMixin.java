package dev.betterxray.mixin;

//? if >=1.21.11 {
//? if >=26.3 && <26.4 {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?}
import dev.betterxray.render.RenderSetupCopy;
//? if >=26.4 {
/*import net.minecraft.client.renderer.oit.OitStage;
import java.util.function.Function;
*///?} else if >=26.3 {
import net.minecraft.client.renderer.oit.OitPipelineSet;
//?}
import net.minecraft.client.renderer.rendertype.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Invoker;
//? if >=26.3 {
import org.jspecify.annotations.Nullable;
//?}
import java.util.Map;

@Mixin(RenderSetup.class)
public abstract class RenderSetupMixin implements RenderSetupCopy {
    @Shadow @Final private Map<String, ?> textures;
    @Shadow @Final private boolean useLightmap;
    @Shadow @Final private boolean useOverlay;
    @Shadow @Final private LayeringTransform layeringTransform;
    //? if >=26.4 {
    /*@Shadow @Final private Function<@Nullable OitStage, RenderPipeline> pipelineProvider;
    @Shadow @Final private @Nullable String outlineTextureName;
    @Shadow @Final private boolean forceSolidModelPhase;
    *///?} else if >=26.3 {
    @Shadow @Final private @Nullable OitPipelineSet oitPipelineSet;
    @Shadow @Final private @Nullable String outlineTextureName;
    @Shadow @Final private boolean forceSolidModelPhase;
    //?} else {
    /*@Shadow @Final private OutputTarget outputTarget;
    *///?}
    @Shadow @Final private TextureTransform textureTransform;
    @Shadow @Final private RenderSetup.OutlineProperty outlineProperty;
    @Shadow @Final private boolean affectsCrumbling;
    //? if <26.1 {
    /*@Shadow @Final private int bufferSize;
    *///?}
    //? if >=26.4 {
    /*@Invoker("<init>")
    private static RenderSetup xray$create(Function<@Nullable OitStage, @Nullable RenderPipeline> pipelines,
        Map<String, ?> textures, boolean lightmap, boolean overlay, LayeringTransform layering,
        TextureTransform transform, RenderSetup.OutlineProperty outline, String outlineTexture,
        boolean crumbling, boolean sort, boolean forceSolid) { throw new AssertionError(); }
    *///?} else if >=26.3 {
    @Invoker("<init>")
    private static RenderSetup xray$create(RenderPipeline pipeline, OitPipelineSet oitPipelines,
        Map<String, ?> textures, boolean lightmap, boolean overlay, LayeringTransform layering,
        TextureTransform transform, RenderSetup.OutlineProperty outline, String outlineTexture,
        boolean crumbling, boolean sort, boolean forceSolid) { throw new AssertionError(); }
    //?} else if >=26.1 {
    /*@Invoker("<init>")
    private static RenderSetup xray$create(RenderPipeline pipeline, Map<String, ?> textures, boolean lightmap,
        boolean overlay, LayeringTransform layering, OutputTarget target, TextureTransform transform,
        RenderSetup.OutlineProperty outline, boolean crumbling, boolean sort) { throw new AssertionError(); }
    *///?} else if forge {
    /*@Shadow @Final private Map<String, ?> texturesWithSamplers;
    @Invoker("<init>")
    private static RenderSetup xray$create(RenderPipeline pipeline, Map<String, ?> textures, boolean lightmap,
        boolean overlay, LayeringTransform layering, OutputTarget target, TextureTransform transform,
        RenderSetup.OutlineProperty outline, boolean crumbling, boolean sort, int bufferSize,
        Map<String, ?> texturesWithSamplers) { throw new AssertionError(); }
    *///?} else {
    /*@Invoker("<init>")
    private static RenderSetup xray$create(RenderPipeline pipeline, Map<String, ?> textures, boolean lightmap,
        boolean overlay, LayeringTransform layering, OutputTarget target, TextureTransform transform,
        RenderSetup.OutlineProperty outline, boolean crumbling, boolean sort, int bufferSize) { throw new AssertionError(); }
    *///?}
    //? if >=26.4 {
    /*@Override public RenderPipeline xray$pipeline() { return pipelineProvider.apply(null); }
    *///?}
    @Override public RenderSetup xray$copy(RenderPipeline pipeline) { return xray$copy(pipeline, true); }
    @Override public RenderSetup xray$copy(RenderPipeline pipeline, boolean sort) {
        //? if >=26.4 {
        /*Function<@Nullable OitStage, RenderPipeline> original = pipelineProvider;
        return xray$create(stage -> stage == null ? pipeline : original.apply(stage), textures, useLightmap, useOverlay,
            layeringTransform, textureTransform, outlineProperty, outlineTextureName, affectsCrumbling, sort, forceSolidModelPhase);
        *///?} else if >=26.3 {
        return xray$create(pipeline, oitPipelineSet, textures, useLightmap, useOverlay, layeringTransform,
            textureTransform, outlineProperty, outlineTextureName, affectsCrumbling, sort, forceSolidModelPhase);
        //?} else if >=26.1 {
        /*return xray$create(pipeline, textures, useLightmap, useOverlay, layeringTransform, outputTarget,
            textureTransform, outlineProperty, affectsCrumbling, sort);
        *///?} else if forge {
        /*return xray$create(pipeline, textures, useLightmap, useOverlay, layeringTransform, outputTarget,
            textureTransform, outlineProperty, affectsCrumbling, sort, bufferSize, texturesWithSamplers);
        *///?} else {
        /*return xray$create(pipeline, textures, useLightmap, useOverlay, layeringTransform, outputTarget,
            textureTransform, outlineProperty, affectsCrumbling, sort, bufferSize);
        *///?}
    }
}
//?}
