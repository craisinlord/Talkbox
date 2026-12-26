package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.npc.Villager;

public final class VillagerPiecesLayer<M extends VillagerModel<Villager>> extends RenderLayer<Villager, M> {
    public VillagerPiecesLayer(RenderLayerParent<Villager, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Villager villager, float swing, float swingAmount,
            float partialTick, float age, float headYaw, float headPitch) {
        VillagerDress dress = TalkboxClient.ready() ? TalkboxClient.state().disguises().dressOf(villager) : null;
        if (dress == null || !dress.wearsClothes() || villager.isBaby() || villager.isInvisible()) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(villager, 0f);
        for (VillagerPieces.Extra extra : TalkboxClient.state().disguises().pieces(dress).extras()) {
            ModelPart part = getParentModel().root().getChild(extra.part());
            if (!part.visible) {
                continue;
            }
            pose.pushPose();
            part.translateAndRotate(pose);
            extra.piece().render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(extra.texture())), light, overlay);
            pose.popPose();
        }
    }
}
