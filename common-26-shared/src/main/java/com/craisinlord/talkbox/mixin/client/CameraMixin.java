package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.camera.CameraTilt;
import com.craisinlord.talkbox.client.camera.ConversationCamera;
import com.craisinlord.talkbox.client.cinematic.McCinematicView;
import com.craisinlord.talkbox.core.sequence.client.CameraPose;
import com.craisinlord.talkbox.core.sequence.client.CinematicFrame;
import net.minecraft.client.Camera;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Unique
    private static final int TALKBOX$VIEW_DIRTY = 3;

    @Shadow
    private boolean detached;

    @Shadow
    private float xRot;

    @Shadow
    private float yRot;

    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    @Final
    private Vector3f up;

    @Shadow
    @Final
    private Vector3f left;

    @Shadow
    private int matrixPropertiesDirty;

    @Unique
    private final CameraTilt talkbox$tilt = new CameraTilt();

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void talkbox$cinematicCamera(float partialTick, CallbackInfo ci) {
        if (!TalkboxClient.ready()) {
            return;
        }
        McCinematicView view = TalkboxClient.state().cinematicView();
        talkbox$aim(view);
        float roll = talkbox$tilt.apply(view, TalkboxClient.state().camera());
        if (roll != 0f) {
            talkbox$roll(roll);
        }
    }

    @Unique
    private void talkbox$aim(McCinematicView view) {
        if (!view.controlsCamera()) {
            talkbox$conversationCamera(view);
        }
        if (!view.active()) {
            return;
        }
        CinematicFrame frame = view.frame();
        CameraPose pose = frame.camera();
        if (pose != null && pose.position().isFinite()) {
            setPosition(pose.position().x(), pose.position().y(), pose.position().z());
            setRotation(pose.yaw() + frame.shakeYaw(), pose.pitch() + frame.shakePitch());
            detached = !view.nearOwnBody(pose.position().x(), pose.position().y(), pose.position().z());
        } else if (view.shakes()) {
            setRotation(yRot + frame.shakeYaw(), xRot + frame.shakePitch());
        }
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void talkbox$adjustFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!TalkboxClient.ready()) {
            return;
        }
        McCinematicView view = TalkboxClient.state().cinematicView();
        if (view.controlsCamera()) {
            CameraPose pose = view.frame().camera();
            if (pose != null && pose.hasFov()) {
                cir.setReturnValue(pose.fov());
                return;
            }
        }
        float original = cir.getReturnValueF();
        float adjusted = (float) TalkboxClient.state().camera().applyFov(original);
        if (adjusted != original) {
            cir.setReturnValue(adjusted);
        }
    }

    @Unique
    private void talkbox$roll(float degrees) {
        rotation.rotateZ((float) Math.toRadians(-degrees));
        up.set(0f, 1f, 0f).rotate(rotation);
        left.set(-1f, 0f, 0f).rotate(rotation);
        matrixPropertiesDirty |= TALKBOX$VIEW_DIRTY;
    }

    @Unique
    private void talkbox$conversationCamera(McCinematicView view) {
        CameraPose pose = TalkboxClient.state().camera().pose();
        if (pose != null && pose.position().isFinite()) {
            setPosition(pose.position().x(), pose.position().y(), pose.position().z());
            setRotation(pose.yaw(), pose.pitch());
            detached = !view.nearOwnBody(pose.position().x(), pose.position().y(), pose.position().z(), ConversationCamera.OWN_BODY_MARGIN);
        }
    }
}
