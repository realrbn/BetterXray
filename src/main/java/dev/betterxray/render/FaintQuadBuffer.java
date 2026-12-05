package dev.betterxray.render;

/**
 * Fabric 26.4: the terrain vertex data has no per-vertex alpha any more (the color's alpha byte is
 * overwritten by the brightness and the terrain shader writes 1.0). Faint X-Ray quads carry their
 * transparency (255 - alpha) in the unused top byte of the packed position instead
 * (SectionBufferBuilderMixin); the X-Ray terrain pipelines read it (TerrainShaderPatch).
 */
public interface FaintQuadBuffer {
    /** Transparency (0 = opaque, 255 = invisible) of the quads added until it is reset to 0. */
    void xray$setTransparency(int transparency);
}
