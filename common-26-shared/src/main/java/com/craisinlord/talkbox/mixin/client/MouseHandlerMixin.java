package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void talkbox$lockLook(double movementTime, CallbackInfo ci) {
        if (TalkboxClient.ready() && (TalkboxClient.state().camera().locksLook()
                || TalkboxClient.state().cinematicView().locksPlayer())) {
            ci.cancel();
        }
    }
}
