package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "update", at = @At("HEAD"))
    private void talkbox$beforeCamera(CallbackInfo ci) {
        TalkboxClient.onRenderFrame(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void talkbox$hideHand(CallbackInfo ci) {
        if (TalkboxClient.ready() && TalkboxClient.state().hidesHand()) {
            ci.cancel();
        }
    }
}
