package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Supplier;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

public final class NpcBodyRenderer extends LivingEntityRenderer<TalkboxNpcEntity, NpcPlayerModel> {
    public static final float PLAYER_SCALE = 0.9375f;
    public static final float SHADOW_RADIUS = 0.5f;
    public static final float SIT_DROP = 0.5f;
    public static final float KNEEL_DROP = 0.35f;
    public static final float LEAN_DEGREES = 7f;
    public static final float SLEEP_LIFT = 0.15f;
    public static final float SLEEP_DEGREES = 90f;
    public static final float SLEEP_TURN = 180f;
    public static final float SLEEP_CENTER = 0.9f;
    public static final float SLEEP_LABEL_HEIGHT = 0.6f;

    private final Supplier<NpcSkinCache> skins;

    public NpcBodyRenderer(EntityRendererProvider.Context context, boolean slim, Supplier<NpcSkinCache> skins) {
        super(context, new NpcPlayerModel(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim),
                SHADOW_RADIUS);
        this.skins = skins;
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_INNER_ARMOR
                        : ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_OUTER_ARMOR
                        : ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
        NpcBodyLayers.applyTo(this);
    }

    void addExtraLayer(RenderLayer<TalkboxNpcEntity, NpcPlayerModel> layer) {
        addLayer(layer);
    }

    @Override
    public ResourceLocation getTextureLocation(TalkboxNpcEntity entity) {
        return skins.get().resolve(entity.skin(), entity.slimArms()).texture();
    }

    @Override
    protected void scale(TalkboxNpcEntity entity, PoseStack pose, float partialTick) {
        float scale = PLAYER_SCALE * entity.npcScale();
        pose.scale(scale, scale, scale);
    }

    @Override
    protected void setupRotations(TalkboxNpcEntity entity, PoseStack pose, float bob, float bodyYaw, float partialTick) {
        super.setupRotations(entity, pose, bob, bodyYaw, partialTick);
        switch (NpcPose.parse(entity.effectivePose())) {
            case SIT -> {
                if (!entity.isPassenger()) {
                    pose.translate(0f, -SIT_DROP * entity.npcScale(), 0f);
                }
            }
            case KNEEL -> pose.translate(0f, -KNEEL_DROP * entity.npcScale(), 0f);
            case LEAN -> pose.mulPose(Axis.XP.rotationDegrees(-LEAN_DEGREES));
            case SLEEP -> {
                pose.translate(0f, SLEEP_LIFT * entity.npcScale(), 0f);
                pose.mulPose(Axis.YP.rotationDegrees(SLEEP_TURN));
                pose.mulPose(Axis.XP.rotationDegrees(SLEEP_DEGREES));
                pose.translate(0f, -SLEEP_CENTER * entity.npcScale(), 0f);
            }
            default -> {
            }
        }
    }

    @Override
    protected boolean shouldShowName(TalkboxNpcEntity entity) {
        return false;
    }
}
