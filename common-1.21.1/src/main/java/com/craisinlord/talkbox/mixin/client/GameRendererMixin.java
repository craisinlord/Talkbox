package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.cinematic.McCinematicView;
import com.craisinlord.talkbox.core.sequence.client.CameraPose;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void talkbox$beforeRenderLevel(DeltaTracker deltaTracker, CallbackInfo ci) {
        TalkboxClient.onRenderFrame(deltaTracker.getGameTimeDeltaPartialTick(true));
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void talkbox$adjustFov(Camera camera, float partialTick, boolean useFovSetting,
            CallbackInfoReturnable<Double> cir) {
        if (!TalkboxClient.ready()) {
            return;
        }
        McCinematicView view = TalkboxClient.state().cinematicView();
        if (useFovSetting && view.controlsCamera()) {
            CameraPose pose = view.frame().camera();
            if (pose.hasFov()) {
                cir.setReturnValue((double) pose.fov());
                return;
            }
        }
        double original = cir.getReturnValue();
        double adjusted = TalkboxClient.state().camera().applyFov(original);
        if (adjusted != original) {
            cir.setReturnValue(adjusted);
        }
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void talkbox$hideHand(Camera camera, float partialTick, Matrix4f projection, CallbackInfo ci) {
        if (TalkboxClient.ready() && TalkboxClient.state().hidesHand()) {
            ci.cancel();
        }
    }
}
