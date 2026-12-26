package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;

public final class ArmedVillagerModel extends VillagerModel<Villager> implements ArmedModel {
    private static final String RIGHT_ARM = "right_arm";
    private static final String LEFT_ARM = "left_arm";
    private static final int TEXTURE_SIZE = 64;
    private static final float SHOULDER_X = 6f;
    private static final float SHOULDER_Y = 2f;
    private static final float HAND_GROW = 0.6f;
    private static final float READY_PITCH = -(float) Math.PI / 10f;
    private static final float BREATH_ROLL = 0.05f;

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart foldedArms;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private TalkboxNpcEntity npc;
    private float partialTick;

    private ArmedVillagerModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.foldedArms = root.getChild("arms");
        this.rightArm = root.getChild(RIGHT_ARM);
        this.leftArm = root.getChild(LEFT_ARM);
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        foldedArms.visible = false;
    }

    static ArmedVillagerModel create() {
        MeshDefinition mesh = VillagerModel.createBodyModel();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild(RIGHT_ARM, arm(false), PartPose.offset(-SHOULDER_X, SHOULDER_Y, 0f));
        root.addOrReplaceChild(LEFT_ARM, arm(true), PartPose.offset(SHOULDER_X, SHOULDER_Y, 0f));
        return new ArmedVillagerModel(LayerDefinition.create(mesh, TEXTURE_SIZE, TEXTURE_SIZE).bakeRoot());
    }

    private static CubeListBuilder arm(boolean left) {
        return CubeListBuilder.create().mirror(left)
                .texOffs(44, 22).addBox(-2f, -2f, -2f, 4f, 8f, 4f)
                .texOffs(40, 38).addBox(-2f, 6f, -2f, 4f, 3f, 4f)
                .texOffs(24, 0).addBox(-1f, 8.4f, -1f, 2f, 2f, 2f, new CubeDeformation(HAND_GROW));
    }

    void draw(TalkboxNpcEntity drawn, float tick) {
        npc = drawn;
        partialTick = tick;
    }

    @Override
    public void setupAnim(Villager villager, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        root().getAllParts().forEach(ModelPart::resetPose);
        super.setupAnim(villager, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        float stride = Mth.cos(limbSwing * 0.6662f) * limbSwingAmount;
        rightArm.xRot = -stride;
        leftArm.xRot = stride;
        ItemStack weapon = villager.getMainHandItem();
        boolean leftHanded = villager.getMainArm() == HumanoidArm.LEFT;
        ModelPart main = leftHanded ? leftArm : rightArm;
        ModelPart other = leftHanded ? rightArm : leftArm;
        float side = leftHanded ? -1f : 1f;
        float breath = Mth.cos(age * 0.09f) * BREATH_ROLL + BREATH_ROLL;
        rightArm.zRot = breath;
        leftArm.zRot = -breath;
        if (weapon.getItem() instanceof BowItem || weapon.getItem() instanceof CrossbowItem) {
            aim(main, other, side);
        } else if (!weapon.isEmpty()) {
            main.xRot = main.xRot * 0.5f + READY_PITCH;
        }
        float attack = Math.max(attackTime, npc == null ? 0f : npc.getAttackAnim(partialTick));
        if (attack > 0f) {
            swing(main, attack, side);
        }
        if (npc != null) {
            PartPose rightStep = rightLeg.storePose();
            PartPose leftStep = leftLeg.storePose();
            NpcModelAnimations.animate(npc, new NpcModelAnimations.Limbs(head, body, rightArm, leftArm, rightLeg, leftLeg), partialTick);
            rightLeg.loadPose(rightStep);
            leftLeg.loadPose(leftStep);
        }
    }

    private void aim(ModelPart main, ModelPart other, float side) {
        main.xRot = -(float) Math.PI / 2f + head.xRot;
        main.yRot = -0.1f * side + head.yRot;
        main.zRot = 0f;
        other.xRot = -(float) Math.PI / 2f + head.xRot;
        other.yRot = 0.5f * side + head.yRot;
        other.zRot = 0f;
    }

    private void swing(ModelPart main, float attack, float side) {
        float turn = Mth.sin(Mth.sqrt(attack) * Mth.TWO_PI) * 0.2f * side;
        body.yRot = turn;
        rightArm.z = Mth.sin(turn) * SHOULDER_X;
        rightArm.x = -Mth.cos(turn) * SHOULDER_X;
        leftArm.z = -Mth.sin(turn) * SHOULDER_X;
        leftArm.x = Mth.cos(turn) * SHOULDER_X;
        rightArm.yRot += turn;
        leftArm.yRot += turn;
        float eased = 1f - attack;
        eased = 1f - eased * eased * eased * eased;
        float chop = Mth.sin(eased * Mth.PI);
        float reach = Mth.sin(attack * Mth.PI) * -(head.xRot - 0.7f) * 0.75f;
        main.xRot -= chop * 1.2f + reach;
        main.yRot += turn * 2f;
        main.zRot += Mth.sin(attack * Mth.PI) * -0.4f * side;
    }

    @Override
    public void translateToHand(HumanoidArm arm, PoseStack pose) {
        (arm == HumanoidArm.LEFT ? leftArm : rightArm).translateAndRotate(pose);
    }
}
