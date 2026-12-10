package com.craisinlord.talkbox.compat.animation;

import com.craisinlord.talkbox.client.entity.NpcModelAnimations;
import com.craisinlord.talkbox.client.entity.NpcPlayerModel;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import dev.kosmx.playerAnim.api.IPlayable;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.impl.animation.AnimationApplier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;

final class NpcAnimator implements NpcModelAnimations.Animator {
    private static final int FADE_TICKS = 3;
    private static final int MAX_CATCH_UP = 20;

    private static final class State {
        final AnimationStack stack = new AnimationStack();
        final ModifierLayer<IAnimation> layer = new ModifierLayer<>();
        final AnimationApplier applier = new AnimationApplier(stack);
        String played = "";
        int tick = -1;

        State() {
            stack.addAnimLayer(1000, layer);
        }
    }

    private final Map<TalkboxNpcEntity, State> states = new WeakHashMap<>();

    private NpcAnimator() {}

    static void install() {
        NpcModelAnimations.use(new NpcAnimator());
    }

    @Override
    public void animate(TalkboxNpcEntity entity, NpcPlayerModel model, float partialTick) {
        String animation = entity.animation();
        State state = states.get(entity);
        if (state == null) {
            if (animation.isEmpty()) {
                return;
            }
            state = new State();
            state.played = animation;
            state.tick = entity.tickCount;
            states.put(entity, state);
            start(state, animation);
        } else if (!animation.equals(state.played)) {
            state.played = animation;
            start(state, animation);
        }
        int elapsed = Math.min(MAX_CATCH_UP, entity.tickCount - state.tick);
        for (int i = 0; i < elapsed; i++) {
            state.stack.tick();
        }
        state.tick = entity.tickCount;
        state.applier.setTickDelta(partialTick);
        if (!state.applier.isActive()) {
            return;
        }
        state.applier.updatePart("head", model.head);
        state.applier.updatePart("torso", model.body);
        state.applier.updatePart("rightArm", model.rightArm);
        state.applier.updatePart("leftArm", model.leftArm);
        state.applier.updatePart("rightLeg", model.rightLeg);
        state.applier.updatePart("leftLeg", model.leftLeg);
    }

    private static void start(State state, String data) {
        int bar = data.indexOf('|');
        String id = bar < 0 ? data : data.substring(bar + 1);
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return;
        }
        IPlayable playable = PlayerAnimationRegistry.getAnimationOptional(location).orElse(null);
        if (playable instanceof KeyframeAnimation keyframes) {
            state.layer.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(FADE_TICKS, Ease.INOUTSINE), new KeyframeAnimationPlayer(keyframes));
        }
    }
}
