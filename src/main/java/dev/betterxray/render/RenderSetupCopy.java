package dev.betterxray.render;

//? if >=1.21.11 {
//? if >=26.3 && <26.4 {
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
*///?}
import net.minecraft.client.renderer.rendertype.RenderSetup;
public interface RenderSetupCopy {
    /** The same setup drawn with another pipeline (26.4: outside OIT stages; the stages keep theirs). */
    RenderSetup xray$copy(RenderPipeline pipeline);
    /** The same, with sorting on upload switched on or off (only quads can be sorted). */
    RenderSetup xray$copy(RenderPipeline pipeline, boolean sort);
    //? if >=26.4 {
    /*/^* The pipeline outside OIT stages (26.4 render types no longer expose it). ^/
    RenderPipeline xray$pipeline();
    *///?}
}
//?}
