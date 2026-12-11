package dev.betterxray.mixin;

//? if (fabric || forge) && >=26.4 {
/*import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import dev.betterxray.render.FaintQuadBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// 26.4 packs a terrain quad's position into the low 24 bits of its first int; the shader ignores the
// top byte. Faint X-Ray quads store their transparency there (FaintQuadBuffer, TerrainShaderPatch);
// every other quad keeps 0 (opaque), so vanilla and selected geometry is unchanged.
@Mixin(SectionBufferBuilder.class)
public abstract class SectionBufferBuilderMixin implements FaintQuadBuffer {
    @Unique private int xray$transparency;

    @Override public void xray$setTransparency(int transparency) { xray$transparency = transparency & 0xff; }

    @ModifyArg(method = "addQuad(Lnet/minecraft/client/resources/model/geometry/BakedQuad;FFFIIJ)V",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryUtil;memPutInt(JI)V", ordinal = 0), index = 1)
    private int xray$transparency(int positionPacked) {
        return (positionPacked & 0x00ffffff) | (xray$transparency << 24);
    }
}
*///?}
