package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.input.MouseButtons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void talkbox$trackButton(long handle, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (handle == Minecraft.getInstance().getWindow().handle()) {
            MouseButtons.set(button.button(), action == 1);
        }
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void talkbox$lockLook(double movementTime, CallbackInfo ci) {
        if (TalkboxClient.ready() && (TalkboxClient.state().camera().locksLook()
                || TalkboxClient.state().cinematicView().locksPlayer())) {
            ci.cancel();
        }
    }
}
