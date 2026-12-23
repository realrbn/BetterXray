package dev.betterxray.mixin;

import dev.betterxray.render.CavePocket;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Light sent by the server: applied some frames after its chunk and without ClientChunkCache.onLightUpdate. */
@Mixin(ClientPacketListener.class)
public abstract class CaveLightPacketMixin {
    @Shadow private ClientLevel level;

    @Inject(method = "applyLightData", at = @At("TAIL"))
    private void betterxray$lightApplied(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true, ordinal = 0) int x,
                                         @com.llamalad7.mixinextras.sugar.Local(argsOnly = true, ordinal = 1) int z) {
        if (level != null) CavePocket.changed(level, x, z);
    }
}
