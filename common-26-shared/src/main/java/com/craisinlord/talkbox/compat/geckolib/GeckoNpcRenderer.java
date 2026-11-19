package com.craisinlord.talkbox.compat.geckolib;

import com.geckolib.animation.AnimationProcessor;
import com.geckolib.animation.state.AnimationPoint;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.animation.state.ControllerState;
import com.geckolib.cache.animation.BoneAnimation;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.GeoObjectRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

final class GeckoNpcRenderer extends GeoObjectRenderer<GeckoNpc, Void, GeckoNpcState> {
    private static final float LIFT = 0.01f;
    private static final float MID_TICK = 0.5f;
    private static final ControllerState[] NO_STATES = new ControllerState[0];

    GeckoNpcRenderer(GeckoNpcModel model) {
        super(model);
        withScale(model.definition.scale());
        withRenderLayer(new GeckoNpcItems(this));
    }

    GeckoNpcModel npcModel() {
        return (GeckoNpcModel) model;
    }

    @Override
    public GeckoNpcState createRenderState(GeckoNpc npc, Void related) {
        return new GeckoNpcState();
    }

    @Override
    public long getInstanceId(GeckoNpc npc, Void related) {
        return npc.npc.getId();
    }

    @Override
    public int getPackedOverlay(GeckoNpc npc, Void related, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(npc.npc.hurtTime > 0 || npc.npc.deathTime > 0));
    }

    @Override
    public void addRenderData(GeckoNpc npc, Void related, GeckoNpcState state, float partialTick) {
        state.addGeckolibData(DataTickets.TICK, npc.playback.ticks());
        state.addGeckolibData(DataTickets.PARTIAL_TICK, MID_TICK);
        state.addGeckolibData(DataTickets.PACKED_LIGHT, npc.light);
        state.addGeckolibData(DataTickets.POSITION, npc.npc.position());
        state.addGeckolibData(DataTickets.IS_MOVING, npc.npc.walkAnimation.isMoving());
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<GeckoNpcState> pass) {
        pass.poseStack().translate(0f, LIFT, 0f);
    }

    @Override
    public void applyAnimationControllers(RenderPassInfo<GeckoNpcState> pass, BoneSnapshots bones) {
        GeckoNpcState state = pass.renderState();
        ControllerState[] controllers = pass.getOrDefaultGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES, NO_STATES);
        for (int i = 0; i < controllers.length; i++) {
            ControllerState controller = controllers[i];
            boolean gesture = i == controllers.length - 1 && controller.animationPoint().animation().name().equals(state.gesture);
            if (gesture) {
                blend(controller, bones, state.gestureWeight);
            } else {
                AnimationProcessor.createBoneSnapshots(controller, bones);
            }
        }
    }

    private static void blend(ControllerState controller, BoneSnapshots bones, float weight) {
        List<Pose> before = new ArrayList<>();
        remember(controller.animationPoint(), bones, before);
        if (controller.prevAnimationPoint() != null) {
            remember(controller.prevAnimationPoint(), bones, before);
        }
        AnimationProcessor.createBoneSnapshots(controller, bones);
        if (weight < 1f) {
            before.forEach(pose -> pose.blend(weight));
        }
    }

    private static void remember(AnimationPoint point, BoneSnapshots bones, List<Pose> poses) {
        for (BoneAnimation animated : point.animation().boneAnimations()) {
            bones.ifPresent(animated.boneName(), bone -> {
                if (poses.stream().noneMatch(pose -> pose.bone == bone)) {
                    poses.add(new Pose(bone));
                }
            });
        }
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<GeckoNpcState> pass, BoneSnapshots bones) {
        GeckoNpcState state = pass.renderState();
        bones.ifPresent(npcModel().definition.head(), head -> {
            head.setRotX(head.getRotX() + state.headPitch);
            head.setRotY(head.getRotY() + state.headYaw);
        });
    }

    private static final class Pose {
        private final BoneSnapshot bone;
        private final float[] values;

        private Pose(BoneSnapshot bone) {
            this.bone = bone;
            this.values = read(bone);
        }

        private static float[] read(BoneSnapshot bone) {
            return new float[] {bone.getRotX(), bone.getRotY(), bone.getRotZ(), bone.getTranslateX(), bone.getTranslateY(), bone.getTranslateZ(),
                bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()};
        }

        private void blend(float weight) {
            float[] full = read(bone);
            for (int i = 0; i < full.length; i++) {
                full[i] = Mth.lerp(weight, values[i], full[i]);
            }
            bone.setRotation(full[0], full[1], full[2]);
            bone.setTranslation(full[3], full[4], full[5]);
            bone.setScale(full[6], full[7], full[8]);
        }
    }
}
