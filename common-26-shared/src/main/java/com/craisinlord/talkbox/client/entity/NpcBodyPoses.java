package com.craisinlord.talkbox.client.entity;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

final class NpcBodyPoses {
    private static final float CROSSED_ARM_PITCH = -0.95f;
    private static final float CROSSED_ARM_YAW = 0.68f;
    private static final float CROSSED_ARM_ROLL = 0.1f;
    private static final float LEAN_ARM_PITCH = 0.35f;
    private static final float LEAN_ARM_ROLL = 0.12f;
    private static final float KNEEL_LEG_PITCH = -1.45f;
    private static final float KNEEL_SHIN_PITCH = 0.2f;

    private NpcBodyPoses() {}

    static void apply(HumanoidModel<?> model, AvatarRenderState state) {
        if (!(state instanceof NpcBodyState npc)) {
            return;
        }
        switch (npc.npcPose) {
            case CROSSED -> crossArms(model);
            case LEAN -> leanArms(model);
            case KNEEL -> kneel(model);
            default -> {
            }
        }
        if (npc.hasGesture) {
            NpcGestures.apply(model, npc.gesture);
        }
    }

    private static void crossArms(HumanoidModel<?> model) {
        model.rightArm.xRot = CROSSED_ARM_PITCH;
        model.rightArm.yRot = -CROSSED_ARM_YAW;
        model.rightArm.zRot = CROSSED_ARM_ROLL;
        model.leftArm.xRot = CROSSED_ARM_PITCH;
        model.leftArm.yRot = CROSSED_ARM_YAW;
        model.leftArm.zRot = -CROSSED_ARM_ROLL;
    }

    private static void leanArms(HumanoidModel<?> model) {
        model.rightArm.xRot = LEAN_ARM_PITCH;
        model.rightArm.zRot = LEAN_ARM_ROLL;
        model.leftArm.xRot = LEAN_ARM_PITCH;
        model.leftArm.zRot = -LEAN_ARM_ROLL;
    }

    private static void kneel(HumanoidModel<?> model) {
        model.rightLeg.xRot = KNEEL_LEG_PITCH;
        model.rightLeg.yRot = 0f;
        model.leftLeg.xRot = KNEEL_SHIN_PITCH;
        model.leftLeg.yRot = 0f;
    }
}
