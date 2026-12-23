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
            var sodium = new ArrayList<>(List.of("SodiumCaveTaskMixin", "SodiumBlockMixin", "SodiumCullMixin",
                "SodiumFluidMixin", "SodiumFluidFacesMixin"));
            // Sodium 0.9 (26.x).
            //? if >=26.1
            sodium.addAll(List.of("SodiumOcclusionMixin", "SodiumMeshOrderMixin", "SodiumPipelineMixin"));
            // Wireframe mode: Sodium 0.8 and older draw terrain with their own GL state.
            //? if <26.1
            /*sodium.add("SodiumWireframeMixin");*/
            // Also Embeddium (Forge 1.20.1), a Sodium 0.5 fork; Sodium 0.5 on Fabric 1.20.1 does not sort translucency.
            //? if >=1.21 || forge
            sodium.add("SodiumSortMixin");
            // 1.20.1: real vertex alpha; Embeddium has it already, Sodium needs a shader patch for it.
            //? if <1.21
            /*sodium.add("SodiumVertexMixin");*/
            //? if fabric && <1.21
            /*sodium.addAll(List.of("SodiumShaderOptionsMixin", "SodiumShaderParserMixin"));*/
            return sodium;
        }
        var mixins = renderMixins();
        // Wireframe mode under vanilla's improved transparency (OIT stage pipelines; 26.4: ChunkLayerMixin).
        //? if >=26.3 && <26.4
        mixins.add("OitWireframeMixin");
        // Fabric and Forge 26.4: vertex alpha for faint terrain (FaintQuadBuffer, TerrainShaderPatch).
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
        /*mixins.add("CaveTaskMixin");*/
        // ESP "full view distance": integrated-server entity tracking (FarEspTracking).
        mixins.add("FarEspTrackingMixin");
        mixins.add("FarEspChunkMapMixin");
        mixins.addAll(GLASS_MIXINS);
        // Forge 1.21.1 lacks a HUD event. NeoForge renamed RenderGuiEvent to RenderHudEvent in 26.4.0.6-beta.
        //? if (forge && >=1.21 && <1.21.11) || (neoforge && >=26.4)
        /*mixins.add("DebugHudMixin");*/
        // Forge 26.4: Gui.setScreen never calls Screen.removed() (ForgeScreenRemovedMixin).
        //? if forge && >=26.4
        /*mixins.add("ForgeScreenRemovedMixin");*/
        return mixins;
    }

    /** Order matters between mixins of the same target class. */
    private static List<String> renderMixins() {
        var mixins = new ArrayList<String>();
        // Block meshing. Comes first: SectionCompilerMixin applies before TranslucentSortMixin (both SectionCompiler).
        // Fabric before 26.4 meshes with Indigo; Forge and NeoForge with the vanilla block renderer (1.21.1 and
        // Forge one call per render type).
        //? if fabric && <26.4
        mixins.add("IndigoMixin");
        //? if fabric && >=1.21.11 && <26.1
        /*mixins.add("IndigoCullMixin");*/
        //? if !fabric
        /*mixins.add("SectionCompilerMixin");*/
        //? if !fabric && >=26.1
        /*mixins.add("ModelBlockRendererMixin");*/
        //? if fabric && >=26.4 {
        /*// Fabric API 0.169.1+ ships Indigo again: it redirects SectionCompiler's block meshing to its own
        // renderer, so the vanilla hooks (SectionCompilerMixin, ModelBlockRendererMixin) would see nothing.
        // Fabric API 0.169.0 has no Indigo.
        mixins.addAll(Platform.indigoTerrain() ? List.of("IndigoMixin", "IndigoAccessor", "IndigoTerrainMixin")
            : List.of("SectionCompilerMixin", "ModelBlockRendererMixin"));
        *///?}
        mixins.addAll(List.of("VisGraphMixin", "FluidMixin", "TranslucentSortMixin", "TranslucentResortMixin",
            "FullbrightLightmapMixin", "FullbrightKeyMixin", "KeyMappingMixin", "HighlightLevelMixin", "CaveLightMixin", "CaveLightPacketMixin", "UnderwaterFogMixin",
            "UnderwaterOverlayMixin", "UnderwaterParticleMixin", "ParticleMixin"));
        //? if >=1.21.11 {
        mixins.addAll(List.of("ChunkLayerMixin", "RenderSetupMixin", "RenderTypeAccessor", "BlockEntityStateAccessor",
            "BlockEntityDispatcherMixin", "ModelSubmitMixin", "HighlightRenderMixin", "MobEspStateMixin",
            "MobEspExtractorMixin", "MobEspRenderMixin", "GameRendererAccessor"));
        //?} else {
        /*mixins.addAll(List.of("TranslucentDepthMixin", "BlockEntityMixin", "MobEspOutlineMixin", "MobEspLevelMixin",
            "MobEspVisibilityMixin", "MobEspSectionMixin", "NameTagMixin", "ChunkMapAccessor"));
        *///?}
        // After TranslucentSortMixin (both SectionCompiler).
        //? if fabric && <1.21.11
        /*mixins.addAll(List.of("TerrainMixin", "ModelRendererMixin"));*/
        return mixins;
    }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
