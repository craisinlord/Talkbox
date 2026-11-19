package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.client.entity.PoseRotations;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.PerBoneRender;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;

final class GeckoNpcItems extends GeoRenderLayer<GeckoNpc, Void, GeckoNpcState> {
    private static final float TILT = -90f;
    private static final float ALONG = 0.125f;
    private static final float ABOVE = -0.0625f;

    GeckoNpcItems(GeoRenderer<GeckoNpc, Void, GeckoNpcState> renderer) {
        super(renderer);
    }

    @Override
    public void addRenderData(GeckoNpc npc, Void related, GeckoNpcState state, float partialTick) {
        update(npc, HumanoidArm.RIGHT, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, state.rightItem);
        update(npc, HumanoidArm.LEFT, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, state.leftItem);
    }

    private static void update(GeckoNpc npc, HumanoidArm arm, ItemDisplayContext context, ItemStackRenderState state) {
        EquipmentSlot slot = arm == npc.npc.getMainArm() ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        Minecraft.getInstance().getItemModelResolver().updateForLiving(state, npc.npc.getItemBySlot(slot), context, npc.npc);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<GeckoNpcState> pass, BiConsumer<GeoBone, PerBoneRender<GeckoNpcState>> bones) {
        GeckoNpcModel model = (GeckoNpcModel) getGeoModel();
        add(pass, model.definition.rightItem(), pass.renderState().rightItem, bones);
        add(pass, model.definition.leftItem(), pass.renderState().leftItem, bones);
    }

    private static void add(RenderPassInfo<GeckoNpcState> pass, String bone, ItemStackRenderState item,
            BiConsumer<GeoBone, PerBoneRender<GeckoNpcState>> bones) {
        if (!item.isEmpty()) {
            pass.model().getBone(bone).ifPresent(found -> bones.accept(found, (info, at, collector) -> {
                PoseStack pose = info.poseStack();
                PoseRotations.rotate(pose, Axis.XP.rotationDegrees(TILT));
                pose.translate(0f, ALONG, ABOVE);
                item.submit(pose, collector, info.packedLight(), OverlayTexture.NO_OVERLAY, 0);
            }));
        }
    }
}
