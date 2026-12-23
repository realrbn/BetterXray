package dev.betterxray.mixin;

import dev.betterxray.render.CavePocket;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Light the client computed itself; Cave-Find tells caves from outdoor space by their sky light. */
@Mixin(ClientChunkCache.class)
public abstract class CaveLightMixin {
    @Shadow @Final ClientLevel level;

    @Inject(method = "onLightUpdate", at = @At("TAIL"))
    private void betterxray$lightChanged(LightLayer layer, SectionPos section, CallbackInfo ci) {
        if (layer == LightLayer.SKY) CavePocket.changed(level, section.x(), section.z());
    }
}
