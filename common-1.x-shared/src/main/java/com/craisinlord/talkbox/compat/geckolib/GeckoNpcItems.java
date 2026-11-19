package com.craisinlord.talkbox.compat.geckolib;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

final class GeckoNpcItems extends BlockAndItemGeoLayer<GeckoNpc> {
    private static final float TILT = -90f;
    private static final float ALONG = 0.125f;
    private static final float ABOVE = -0.0625f;

    GeckoNpcItems(GeoRenderer<GeckoNpc> renderer) {
        super(renderer);
    }

    @Override
    protected ItemStack getStackForBone(GeoBone bone, GeckoNpc npc) {
        HumanoidArm arm = arm(bone, npc);
        if (arm == null) {
            return null;
        }
        ItemStack stack = npc.npc.getItemBySlot(arm == npc.npc.getMainArm() ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        return stack.isEmpty() ? null : stack;
    }

    private static HumanoidArm arm(GeoBone bone, GeckoNpc npc) {
        if (bone.getName().equals(npc.model.definition.rightItem())) {
            return HumanoidArm.RIGHT;
        }
        return bone.getName().equals(npc.model.definition.leftItem()) ? HumanoidArm.LEFT : null;
    }

    @Override
    protected void renderStackForBone(PoseStack pose, GeoBone bone, ItemStack stack, GeckoNpc npc, MultiBufferSource buffers, float partialTick,
            int light, int overlay) {
        boolean left = arm(bone, npc) == HumanoidArm.LEFT;
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.translate(0f, ALONG, ABOVE);
        Minecraft.getInstance().getItemRenderer().renderStatic(npc.npc, stack,
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left, pose, buffers,
                npc.npc.level(), light, OverlayTexture.NO_OVERLAY, npc.npc.getId());
    }
}
