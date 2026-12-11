package dev.betterxray.mixin;

//? if (fabric || forge) && >=26.4 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.betterxray.render.TerrainShaderPatch;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Patches minecraft:core/terrain.vsh as it is loaded, so the X-Ray terrain pipelines (shader flag
// BETTERXRAY_VERTEX_ALPHA, XRayPipelines) get the faint quads' alpha; without the flag it is unchanged.
@Mixin(ShaderManager.class)
public abstract class TerrainShaderMixin {
    @WrapOperation(method = "loadShader",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
    private static String xray$patch(Resource resource, Operation<String> original, @Local(argsOnly = true) Identifier location) {
        String source = original.call(resource);
        return TerrainShaderPatch.VERTEX_SHADER.equals(location) ? TerrainShaderPatch.apply(source) : source;
    }
}
*///?}
