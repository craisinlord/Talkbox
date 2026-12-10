package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.gesture.GesturePose;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

public final class NpcPlayerModel extends PlayerModel<TalkboxNpcEntity> {
    private static final float CROSSED_ARM_PITCH = -0.95f;
    private static final float CROSSED_ARM_YAW = 0.68f;
    private static final float CROSSED_ARM_ROLL = 0.1f;
    private static final float LEAN_ARM_PITCH = 0.35f;
    private static final float LEAN_ARM_ROLL = 0.12f;
    private static final float KNEEL_LEG_PITCH = -1.45f;
    private static final float KNEEL_SHIN_PITCH = 0.2f;

    private static final float LEG_SPREAD = 1.9f;

    private final GesturePose gesture = new GesturePose();

    public NpcPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(TalkboxNpcEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
        NpcPose pose = NpcPose.parse(entity.effectivePose());
        riding = riding || pose == NpcPose.SIT;
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        head.x = 0f;
        head.z = 0f;
        head.zRot = 0f;
        body.x = 0f;
        body.z = 0f;
        body.zRot = 0f;
        rightLeg.x = -LEG_SPREAD;
        leftLeg.x = LEG_SPREAD;
        switch (pose) {
            case CROSSED -> crossArms();
            case LEAN -> leanArms();
            case KNEEL -> kneel();
            default -> {
            }
        }
        if (NpcGestures.sample(entity, gesture)) {
            NpcGestures.apply(this, gesture);
        }
        NpcModelAnimations.animate(entity, this, ageInTicks - entity.tickCount);
        syncOuterLayer();
    }

    private void crossArms() {
        rightArm.xRot = CROSSED_ARM_PITCH;
        rightArm.yRot = -CROSSED_ARM_YAW;
        rightArm.zRot = CROSSED_ARM_ROLL;
        leftArm.xRot = CROSSED_ARM_PITCH;
        leftArm.yRot = CROSSED_ARM_YAW;
        leftArm.zRot = -CROSSED_ARM_ROLL;
    }

    private void leanArms() {
        rightArm.xRot = LEAN_ARM_PITCH;
        rightArm.zRot = LEAN_ARM_ROLL;
        leftArm.xRot = LEAN_ARM_PITCH;
        leftArm.zRot = -LEAN_ARM_ROLL;
    }

    private void kneel() {
        rightLeg.xRot = KNEEL_LEG_PITCH;
        rightLeg.yRot = 0f;
        leftLeg.xRot = KNEEL_SHIN_PITCH;
        leftLeg.yRot = 0f;
    }

    private void syncOuterLayer() {
        leftSleeve.copyFrom(leftArm);
        rightSleeve.copyFrom(rightArm);
        leftPants.copyFrom(leftLeg);
        rightPants.copyFrom(rightLeg);
        jacket.copyFrom(body);
        hat.copyFrom(head);
    }
}
