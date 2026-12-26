package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class GuiMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At("HEAD"), cancellable = true)
    private void talkbox$hideHud(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (TalkboxClient.ready() && TalkboxClient.state().hud().hidden()) {
            TalkboxClient.onRenderOverlays(graphics);
            ci.cancel();
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
            at = @At("TAIL"))
    private void talkbox$renderTracker(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        TalkboxClient.onRenderHud(graphics);
        TalkboxClient.onRenderOverlays(graphics);
    }
}
