package com.craisinlord.talkbox.compat.animation;

import com.craisinlord.talkbox.client.entity.NpcModelAnimations;
import com.craisinlord.talkbox.client.entity.NpcPlayerModel;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.util.RenderUtil;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.HumanoidAnimationController;
import com.zigythebird.playeranimcore.animation.layered.AnimationStack;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.molang.MolangLoader;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

public final class NpcAnimator implements NpcModelAnimations.Animator {
    private static final int FADE_TICKS = 3;
    private static final int MAX_CATCH_UP = 20;
    private static final int LAYER_PRIORITY = 1000;

    private static final class State implements NpcModelAnimations.Pose {
        final AnimationStack stack = new AnimationStack();
        final HumanoidAnimationController controller = new HumanoidAnimationController((controller, data, setter) -> PlayState.STOP, MolangLoader::createNewEngine);
        final PlayerAnimBone head = new PlayerAnimBone("head");
        final PlayerAnimBone torso = new PlayerAnimBone("torso");
        final PlayerAnimBone rightArm = new PlayerAnimBone("right_arm");
        final PlayerAnimBone leftArm = new PlayerAnimBone("left_arm");
        final PlayerAnimBone rightLeg = new PlayerAnimBone("right_leg");
        final PlayerAnimBone leftLeg = new PlayerAnimBone("left_leg");
        String played = "";
        int tick = -1;

        State() {
            stack.addAnimLayer(LAYER_PRIORITY, controller);
        }

        @Override
        public void apply(NpcPlayerModel model) {
            if (!stack.isActive()) {
                return;
            }
            update(model.head, head);
            update(model.body, torso);
            update(model.rightArm, rightArm);
            update(model.leftArm, leftArm);
            update(model.rightLeg, rightLeg);
            update(model.leftLeg, leftLeg);
        }

        private void update(ModelPart part, PlayerAnimBone bone) {
            RenderUtil.copyVanillaPart(part, bone);
            stack.get3DTransform(bone);
            RenderUtil.translatePartToBone(part, bone, part.getInitialPose());
        }
    }

    private final Map<TalkboxNpcEntity, State> states = new WeakHashMap<>();

    public NpcAnimator() {}

    @Override
    public NpcModelAnimations.Pose sample(TalkboxNpcEntity entity, float partialTick) {
        String animation = entity.animation();
        State state = states.get(entity);
        if (state == null) {
            if (animation.isEmpty()) {
                return null;
            }
            state = new State();
            state.tick = entity.tickCount;
            states.put(entity, state);
        }
        if (!animation.equals(state.played)) {
            state.played = animation;
            start(state, animation);
        }
        AnimationData data = data(entity, partialTick);
        int elapsed = Math.min(MAX_CATCH_UP, entity.tickCount - state.tick);
        for (int i = 0; i < elapsed; i++) {
            state.stack.tick(data.copy());
        }
        state.tick = entity.tickCount;
        if (!state.stack.isActive()) {
            return null;
        }
        state.stack.setupAnim(data.copy());
        return state;
    }

    private static AnimationData data(TalkboxNpcEntity entity, float partialTick) {
        Vec3 motion = entity.getDeltaMovement();
        float velocity = (float) ((Math.abs(motion.x) + Math.abs(motion.z)) / 2.0);
        return new AnimationData(velocity, partialTick, false);
    }

    private static void start(State state, String data) {
        int bar = data.indexOf('|');
        String id = bar < 0 ? data : data.substring(bar + 1);
        Identifier location = Identifier.tryParse(id);
        if (location == null) {
            return;
        }
        Animation animation = PlayerAnimResources.getAnimationOptional(location).orElse(null);
        if (animation != null) {
            state.controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(FADE_TICKS, EasingType.EASE_IN_OUT_SINE), animation);
        }
    }
}
