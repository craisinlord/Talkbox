package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void talkbox$hideHud(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (TalkboxClient.ready() && TalkboxClient.state().hud().hidden()) {
            TalkboxClient.onRenderOverlays(graphics);
            ci.cancel();
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void talkbox$renderTracker(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        TalkboxClient.onRenderHud(graphics);
        TalkboxClient.onRenderOverlays(graphics);
    }
}
