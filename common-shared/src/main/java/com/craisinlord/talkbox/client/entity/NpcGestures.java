package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.gesture.GesturePose;
import com.craisinlord.talkbox.core.gesture.client.ClientGestureModel;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

public final class NpcGestures {
    private static final float NECK_TO_HIP = 12f;
    private static final float SHOULDER_TO_HIP = 10f;
    private static final float SHOULDER_WIDTH = 5f;

    private NpcGestures() {}

    public static boolean sample(TalkboxNpcEntity npc, GesturePose out) {
        TalkboxClientController controller = TalkboxClient.state().controller();
        ClientGestureModel gestures = controller.gestures();
        return gestures.activeCount() > 0 && NpcPose.parse(npc.effectivePose()) != NpcPose.SLEEP
                && gestures.sample(npc.getStringUUID(), controller.nowMillis(), out);
    }

    public static float swing(TalkboxNpcEntity npc) {
        TalkboxClientController controller = TalkboxClient.state().controller();
        ClientGestureModel gestures = controller.gestures();
        return gestures.activeCount() > 0 ? gestures.swing(npc.getStringUUID(), controller.nowMillis()) : ClientGestureModel.NO_SWING;
    }

    public static void apply(HumanoidModel<?> model, GesturePose pose) {
        float lowered = 1f - (float) Math.cos(pose.bend);
        float forward = (float) Math.sin(pose.bend);
        model.body.xRot += pose.bend;
        model.body.y += NECK_TO_HIP * lowered;
        model.body.z -= NECK_TO_HIP * forward;
        model.head.y += NECK_TO_HIP * lowered;
        model.head.z -= NECK_TO_HIP * forward;
        model.head.xRot += pose.bend + pose.headPitch;
        model.head.yRot += pose.headYaw;
        model.head.zRot += pose.headRoll;
        arm(model.rightArm, pose.right, pose, lowered, forward);
        arm(model.leftArm, pose.left, pose, lowered, forward);
        turnUpperBody(model, pose);
        model.body.xRot += pose.bodyPitch;
        model.body.yRot += pose.bodyYaw;
        model.body.zRot += pose.bodyRoll;
        limb(model.rightLeg, pose.rightLeg);
        limb(model.leftLeg, pose.leftLeg);
        shift(model.head, pose.headShift, pose.figure);
        shift(model.body, pose.bodyShift, pose.figure);
        shift(model.rightArm, pose.rightShift, pose.figure);
        shift(model.leftArm, pose.leftShift, pose.figure);
        shift(model.rightLeg, pose.rightLegShift, pose.figure);
        shift(model.leftLeg, pose.leftLegShift, pose.figure);
    }

    private static void turnUpperBody(HumanoidModel<?> model, GesturePose pose) {
        if (pose.twist != 0f) {
            float sideways = (float) Math.sin(pose.twist) * SHOULDER_WIDTH;
            float inward = (1f - (float) Math.cos(pose.twist)) * SHOULDER_WIDTH;
            model.body.yRot += pose.twist;
            model.rightArm.x += inward;
            model.rightArm.z += sideways;
            model.rightArm.yRot += pose.twist;
            model.leftArm.x -= inward;
            model.leftArm.z -= sideways;
            model.leftArm.yRot += pose.twist;
        }
        if (pose.lean != 0f) {
            float across = (float) Math.sin(pose.lean);
            float down = 1f - (float) Math.cos(pose.lean);
            model.body.zRot += pose.lean;
            model.body.x += NECK_TO_HIP * across;
            model.body.y += NECK_TO_HIP * down;
            model.head.zRot += pose.lean;
            model.head.x += NECK_TO_HIP * across;
            model.head.y += NECK_TO_HIP * down;
            leanArm(model.rightArm, pose.lean, -SHOULDER_WIDTH, across, down);
            leanArm(model.leftArm, pose.lean, SHOULDER_WIDTH, across, down);
        }
    }

    private static void leanArm(ModelPart part, float lean, float side, float across, float down) {
        part.zRot += lean;
        part.x += SHOULDER_TO_HIP * across - side * down;
        part.y += SHOULDER_TO_HIP * down + side * across;
    }

    private static void limb(ModelPart part, GesturePose.Arm limb) {
        part.xRot = limb.blendPitch(part.xRot);
        part.yRot = limb.blendYaw(part.yRot);
        part.zRot = limb.blendRoll(part.zRot);
    }

    private static void shift(ModelPart part, GesturePose.Shift own, GesturePose.Shift figure) {
        part.x += own.x + figure.x;
        part.y += own.y + figure.y;
        part.z += own.z + figure.z;
    }

    private static void arm(ModelPart part, GesturePose.Arm arm, GesturePose pose, float lowered, float forward) {
        limb(part, arm);
        part.y += SHOULDER_TO_HIP * lowered - pose.shoulderLift;
        part.z -= SHOULDER_TO_HIP * forward;
    }
}
