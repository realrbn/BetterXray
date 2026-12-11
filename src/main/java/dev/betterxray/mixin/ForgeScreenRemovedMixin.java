package dev.betterxray.mixin;

//? if forge && >=26.4 {
/*import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Forge 26.4 (67.0.0-67.0.2): the patched {@code Gui.setScreen} passes the old screen (the field) instead of
 * the new one to the screen-opening event and writes the result back into the field, so its
 * {@code screen != oldScreen} check is always false and {@code oldScreen.removed()} is never called.
 * Better X-Ray's screens publish and save their settings in {@code removed()} (XRayConfigScreen rebuilds
 * the terrain there), so a change made while X-Ray was on only took effect at the next toggle.
 * The call is made up for this mod's screens only; a second call (once Forge is fixed) changes nothing.
 ^/
@Mixin(Gui.class)
abstract class ForgeScreenRemovedMixin {
    @Shadow private @Nullable Screen screen;

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void xray$rememberOld(Screen next, CallbackInfo ci, @Share("old") LocalRef<Screen> old) {
        old.set(screen);
    }

    @Inject(method = "setScreen", at = @At("TAIL"))
    private void xray$removed(Screen next, CallbackInfo ci, @Share("old") LocalRef<Screen> old) {
        Screen previous = old.get();
        if (previous != null && previous != screen && previous.getClass().getName().startsWith("dev.betterxray."))
            previous.removed();
    }
}
*///?}
