package dev.betterxray.mixin;

//? if neoforge && >=26.4 {
/*import dev.betterxray.debug.DebugHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class DebugHudMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void betterxray$debugHud(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        DebugHud.draw(graphics);
    }
}
*///?} else if forge && >=1.21 && <1.21.11 {
/*import dev.betterxray.debug.DebugHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* Forge 1.21.1 has no HUD render event (26.x: AddGuiOverlayLayersEvent, XRayClient): the debug HUD is drawn after the vanilla HUD layers. ^/
@Mixin(Gui.class)
abstract class DebugHudMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void betterxray$debugHud(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        DebugHud.draw(graphics);
    }
}
*///?}
