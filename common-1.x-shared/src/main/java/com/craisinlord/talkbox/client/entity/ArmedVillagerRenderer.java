package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;

public final class ArmedVillagerRenderer extends MobRenderer<Villager, ArmedVillagerModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.tryParse("minecraft:textures/entity/villager/villager.png");
    private static final float VILLAGER_SCALE = 0.9375f;

    ArmedVillagerRenderer(EntityRendererProvider.Context context) {
        super(context, ArmedVillagerModel.create(), NpcBodyRenderer.SHADOW_RADIUS);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
        addLayer(new VillagerProfessionLayer<>(this, context.getResourceManager(), "villager"));
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new VillagerPiecesLayer<>(this));
    }

    public static boolean fits(TalkboxNpcEntity npc, Entity disguise) {
        return npc.isAggressive() && disguise != null && disguise.getType() == EntityType.VILLAGER
                && disguise instanceof Villager villager && !villager.isBaby();
    }

    void render(TalkboxNpcEntity npc, Villager villager, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        model.draw(npc, partialTick);
        try {
            render(villager, yaw, partialTick, pose, buffers, light);
        } finally {
            model.draw(null, 0f);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Villager villager) {
        return TEXTURE;
    }

    @Override
    protected void scale(Villager villager, PoseStack pose, float partialTick) {
        pose.scale(VILLAGER_SCALE, VILLAGER_SCALE, VILLAGER_SCALE);
    }
}
