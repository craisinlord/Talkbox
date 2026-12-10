package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Supplier;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

public final class NpcBodyRenderer extends HumanoidMobRenderer<TalkboxNpcEntity, AvatarRenderState, NpcPlayerModel> {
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
                ArmorModelSet.bake(slim ? ModelLayers.PLAYER_SLIM_ARMOR : ModelLayers.PLAYER_ARMOR,
                        context.getModelSet(), NpcArmorModel::new),
                context.getEquipmentRenderer()));
        NpcBodyLayers.applyTo(this, context, this::addLayer);
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new NpcBodyState();
    }

    @Override
    public void extractRenderState(TalkboxNpcEntity entity, AvatarRenderState avatar, float partialTick) {
        super.extractRenderState(entity, avatar, partialTick);
        NpcBodyLayers.extract(this, entity, avatar);
        if (!(avatar instanceof NpcBodyState state)) {
            return;
        }
        NpcSkinCache.Skin skin = skins.get().resolve(entity.skin(), entity.slimArms());
        state.skinTexture = skin.texture();
        state.npcPose = NpcPose.parse(entity.effectivePose());
        state.hasGesture = NpcGestures.sample(entity, state.gesture);
        state.riding = state.isPassenger;
        state.animation = NpcModelAnimations.sample(entity, partialTick);
        state.isPassenger = state.isPassenger || state.npcPose == NpcPose.SIT;
        state.showHat = true;
        state.showJacket = true;
        state.showLeftPants = true;
        state.showRightPants = true;
        state.showLeftSleeve = true;
        state.showRightSleeve = true;
        state.showCape = false;
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        return state instanceof NpcBodyState npc ? npc.skinTexture : NpcSkinCache.defaultSkin(false).texture();
    }

    @Override
    protected void scale(AvatarRenderState state, PoseStack pose) {
        pose.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override
    protected void setupRotations(AvatarRenderState state, PoseStack pose, float bodyRot, float scale) {
        super.setupRotations(state, pose, bodyRot, scale);
        NpcPose npcPose = state instanceof NpcBodyState npc ? npc.npcPose : NpcPose.STAND;
        boolean riding = state instanceof NpcBodyState npc && npc.riding;
        switch (npcPose) {
            case SIT -> {
                if (!riding) {
                    pose.translate(0f, -SIT_DROP, 0f);
                }
            }
            case KNEEL -> pose.translate(0f, -KNEEL_DROP, 0f);
            case LEAN -> PoseRotations.rotate(pose, Axis.XP.rotationDegrees(-LEAN_DEGREES));
            case SLEEP -> {
                pose.translate(0f, SLEEP_LIFT, 0f);
                PoseRotations.rotate(pose, Axis.YP.rotationDegrees(SLEEP_TURN));
                PoseRotations.rotate(pose, Axis.XP.rotationDegrees(SLEEP_DEGREES));
                pose.translate(0f, -SLEEP_CENTER, 0f);
            }
            default -> {
            }
        }
    }

    @Override
    protected boolean shouldShowName(TalkboxNpcEntity entity, double distanceSquared) {
        return false;
    }
}
