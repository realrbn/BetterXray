package dev.betterxray.mixin;

import dev.betterxray.compat.Platform;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class XRayMixinPlugin implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        boolean sodium = Platform.sodiumLoaded();
        if (mixin.contains(".sodium.")) return sodium;
        if (mixin.contains(".Indigo")) return !sodium;
        return true;
    }
    private String mixinPackage = "";

    /**
     * Glass look of the Better X-Ray screens (gui.GlassTheme), on every target and loader.
     * Before 1.21.11 there is no shared scroll area; the list scrollbar is part of GlassListMixin.
     */
    //? if >=1.21.11 {
    private static final List<String> GLASS_MIXINS = List.of("GlassScreenMixin", "GlassButtonMixin", "GlassSliderMixin",
        "GlassEditBoxMixin", "GlassListMixin", "GlassScrollbarMixin");
    //?} else
    /*private static final List<String> GLASS_MIXINS = List.of("GlassScreenMixin", "GlassButtonMixin", "GlassSliderMixin", "GlassEditBoxMixin", "GlassListMixin");*/

    @Override public void onLoad(String mixinPackage) { this.mixinPackage = mixinPackage; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    /**
     * The mixin classes differ between Minecraft generations, so they are listed here (with
     * Stonecutter conditions) instead of in the JSON configs.
     */
    @Override public List<String> getMixins() {
        // Every target is client code; a dedicated server (NeoForge) must not even look them up.
        if (!Platform.isClient()) return List.of();
        if (mixinPackage.endsWith(".iris")) {
            // Experimental shader opacity patch: Iris internals, optional config.
            //? if irisSupport {
            if (Platform.isModLoaded("iris")) {
                // Iris 1.12 keeps world depth in vanilla's always-on-top pass.
                if (Platform.modVersion("iris").startsWith("1.11.")) return List.of("IrisPatcherMixin", "IrisVertexMixin", "IrisUniformsMixin");
                return List.of("IrisPatcherMixin", "IrisVertexMixin", "IrisUniformsMixin",
                    "IrisGizmoSubmitMixin", "IrisGizmoLinesMixin");
            }
            //?}
            return List.of();
        }
        if (mixinPackage.endsWith(".sodium")) {
            // Without Sodium the targets do not exist; unlisted mixins are never prepared.
            if (!Platform.sodiumLoaded()) return List.of();
            //? if >=26.1 {
            return List.of("SodiumCaveTaskMixin", "SodiumBlockMixin", "SodiumCullMixin", "SodiumOcclusionMixin", "SodiumFluidMixin",
                "SodiumFluidFacesMixin", "SodiumMeshOrderMixin", "SodiumPipelineMixin", "SodiumSortMixin");
            //?} else if >=1.21 {
            /*var sodium = new ArrayList<>(List.of("SodiumCaveTaskMixin", "SodiumBlockMixin", "SodiumCullMixin", "SodiumFluidMixin", "SodiumFluidFacesMixin", "SodiumSortMixin"));
            // Wireframe mode: Sodium 0.8 draws terrain with its own GL state.
            sodium.add("SodiumWireframeMixin");
            return sodium;
            *///?} else if forge {
            /*// Embeddium (Forge 1.20.1), a Sodium 0.5 fork with real vertex alpha: no shader patch.
            return List.of("SodiumBlockMixin", "SodiumCullMixin", "SodiumFluidMixin", "SodiumFluidFacesMixin", "SodiumVertexMixin", "SodiumSortMixin",
                "SodiumWireframeMixin", "SodiumCaveTaskMixin");
            *///?} else {
            /*return List.of("SodiumBlockMixin", "SodiumCullMixin", "SodiumFluidMixin", "SodiumFluidFacesMixin",
                "SodiumVertexMixin", "SodiumShaderOptionsMixin", "SodiumShaderParserMixin", "SodiumWireframeMixin", "SodiumCaveTaskMixin");
            *///?}
        }
        var mixins = new ArrayList<>(renderMixins());
        // Wireframe mode under vanilla's improved transparency (OIT stage pipelines; 26.4: ChunkLayerMixin).
        //? if >=26.3 && <26.4
        mixins.add("OitWireframeMixin");
        // Fabric 26.4: vertex alpha for faint terrain (FaintQuadBuffer, TerrainShaderPatch).
        // With Indigo (Fabric API 0.169.1+) its own terrain shader carries the vertex alpha.
        //? if (fabric || forge) && >=26.4 {
        /*if (!Platform.indigoTerrain()) {
            mixins.add("SectionBufferBuilderMixin");
            mixins.add("TerrainShaderMixin");
        }
        *///?}
        // 26.x vanilla/Indigo meshing (Fabric and NeoForge): fluids after the blocks, water surfaces last (FluidOrder).
        //? if >=26.1
        mixins.add("FluidOrderMixin");
        //? if <26.1
        //mixins.add("CaveTaskMixin");
        // ESP "full view distance": integrated-server entity tracking (FarEspTracking).
        mixins.add("FarEspTrackingMixin");
        mixins.add("FarEspChunkMapMixin");
        mixins.addAll(GLASS_MIXINS);
        // Forge 1.21.1 lacks a HUD event. NeoForge renamed RenderGuiEvent to RenderHudEvent in 26.4.0.6-beta.
        //? if (forge && >=1.21 && <1.21.11) || (neoforge && >=26.4)
        //mixins.add("DebugHudMixin");
        // Forge 26.4: Gui.setScreen never calls Screen.removed() (ForgeScreenRemovedMixin).
        //? if forge && >=26.4
        //mixins.add("ForgeScreenRemovedMixin");
        return mixins;
    }

    private static List<String> renderMixins() {
        //? if fabric && >=26.4 {
        /*// Fabric API 0.169.1+ ships Indigo again: it redirects SectionCompiler's block meshing to its own
        // renderer, so the vanilla hooks (SectionCompilerMixin, ModelBlockRendererMixin) would see nothing.
        if (Platform.indigoTerrain())
            return List.of("IndigoMixin", "IndigoAccessor", "IndigoTerrainMixin", "VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin",
                "ChunkLayerMixin", "RenderSetupMixin", "RenderTypeAccessor", "BlockEntityStateAccessor",
                "BlockEntityDispatcherMixin", "ModelSubmitMixin", "FullbrightLightmapMixin", "FullbrightKeyMixin",
                "KeyMappingMixin", "HighlightLevelMixin", "HighlightRenderMixin", "UnderwaterFogMixin",
                "UnderwaterOverlayMixin", "UnderwaterParticleMixin", "ParticleMixin", "MobEspStateMixin",
                "MobEspExtractorMixin", "MobEspRenderMixin", "GameRendererAccessor");
        *///?}
        //? if (!fabric && >=26.1) || (fabric && >=26.4) {
        /*// Forge, NeoForge and Fabric 26.4 with Fabric API 0.169.0 (no Indigo) mesh with the vanilla block renderer
        // (SectionCompilerMixin) instead of Indigo.
        return List.of("SectionCompilerMixin", "ModelBlockRendererMixin", "VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin",
            "ChunkLayerMixin", "RenderSetupMixin", "RenderTypeAccessor", "BlockEntityStateAccessor",
            "BlockEntityDispatcherMixin", "ModelSubmitMixin", "FullbrightLightmapMixin", "FullbrightKeyMixin",
            "KeyMappingMixin", "HighlightLevelMixin", "HighlightRenderMixin", "UnderwaterFogMixin",
            "UnderwaterOverlayMixin", "UnderwaterParticleMixin", "ParticleMixin", "MobEspStateMixin",
            "MobEspExtractorMixin", "MobEspRenderMixin", "GameRendererAccessor");
        *///?} else if !fabric && <1.21.11 {
        /*// NeoForge 1.21.1 and Forge mesh with the vanilla block renderer, one call per render type (SectionCompilerMixin).
        return List.of("SectionCompilerMixin", "VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin", "TranslucentDepthMixin", "BlockEntityMixin",
            "FullbrightLightmapMixin", "FullbrightKeyMixin", "KeyMappingMixin", "HighlightLevelMixin", "UnderwaterFogMixin",
            "UnderwaterOverlayMixin", "UnderwaterParticleMixin", "ParticleMixin", "MobEspOutlineMixin", "MobEspLevelMixin",
            "MobEspVisibilityMixin", "MobEspSectionMixin", "NameTagMixin", "ChunkMapAccessor");
        *///?} else if !fabric {
        /*return List.of("SectionCompilerMixin", "VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin", "ChunkLayerMixin",
            "RenderSetupMixin", "RenderTypeAccessor", "BlockEntityStateAccessor", "BlockEntityDispatcherMixin",
            "ModelSubmitMixin", "FullbrightLightmapMixin", "FullbrightKeyMixin", "KeyMappingMixin",
            "HighlightLevelMixin", "HighlightRenderMixin", "UnderwaterFogMixin", "UnderwaterOverlayMixin",
            "UnderwaterParticleMixin", "ParticleMixin", "MobEspStateMixin", "MobEspExtractorMixin", "MobEspRenderMixin",
            "GameRendererAccessor");
        *///?} else if >=26.1 {
        return List.of("IndigoMixin", "VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin", "ChunkLayerMixin", "RenderSetupMixin",
            "RenderTypeAccessor", "BlockEntityStateAccessor", "BlockEntityDispatcherMixin", "ModelSubmitMixin",
            "FullbrightLightmapMixin", "FullbrightKeyMixin", "KeyMappingMixin", "HighlightLevelMixin",
            "HighlightRenderMixin", "UnderwaterFogMixin", "UnderwaterOverlayMixin", "UnderwaterParticleMixin",
            "ParticleMixin", "MobEspStateMixin", "MobEspExtractorMixin", "MobEspRenderMixin",
            "GameRendererAccessor");
        //?} else if >=1.21.11 {
        /*return List.of("IndigoMixin", "IndigoCullMixin", "VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin", "ChunkLayerMixin",
            "RenderSetupMixin", "RenderTypeAccessor", "BlockEntityStateAccessor", "BlockEntityDispatcherMixin",
            "ModelSubmitMixin", "FullbrightLightmapMixin", "FullbrightKeyMixin", "KeyMappingMixin",
            "HighlightLevelMixin", "HighlightRenderMixin", "UnderwaterFogMixin", "UnderwaterOverlayMixin",
            "UnderwaterParticleMixin", "ParticleMixin", "MobEspStateMixin", "MobEspExtractorMixin", "MobEspRenderMixin",
            "GameRendererAccessor");
        *///?} else {
        /*return List.of("IndigoMixin", "VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin", "TerrainMixin", "ModelRendererMixin",
            "TranslucentDepthMixin", "BlockEntityMixin", "FullbrightLightmapMixin", "FullbrightKeyMixin",
            "KeyMappingMixin", "HighlightLevelMixin", "UnderwaterFogMixin", "UnderwaterOverlayMixin",
            "UnderwaterParticleMixin", "ParticleMixin", "MobEspOutlineMixin", "MobEspLevelMixin",
            "MobEspVisibilityMixin", "MobEspSectionMixin", "NameTagMixin", "ChunkMapAccessor");
        *///?}
    }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
