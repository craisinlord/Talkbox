package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.core.npc.model.ModelPlayback;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.Animation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

final class GeckoNpc implements GeoAnimatable {
    final GeckoNpcModel model;
    final ModelPlayback playback;
    final TalkboxNpcEntity npc;
    final AnimationController<GeckoNpc> base;
    final AnimationController<GeckoNpc> gesture;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this, false);
    private int gesturePlays;
    private int gestureEndings;
    float headYaw;
    float headPitch;

    GeckoNpc(GeckoNpcModel model, TalkboxNpcEntity npc, long now) {
        this.model = model;
        this.npc = npc;
        this.playback = new ModelPlayback(model.definition, model.animations, model::clip, now);
        int blend = model.definition.blendTicks();
        base = new AnimationController<>(this, "base", blend, this::playBase);
        gesture = new AnimationController<>(this, "gesture", blend, this::playGesture);
        quiet(base);
        quiet(gesture);
    }

    void update(ModelPlayback.Frame frame) {
        playback.update(frame);
        if (gesturePlays != playback.gesturePlays()) {
            gesturePlays = playback.gesturePlays();
            gesture.forceAnimationReset();
        }
        if (gestureEndings != playback.gestureEndings()) {
            gestureEndings = playback.gestureEndings();
            base.forceAnimationReset();
        }
    }

    private PlayState playBase(AnimationState<GeckoNpc> state) {
        return play(state, playback.base());
    }

    private PlayState playGesture(AnimationState<GeckoNpc> state) {
        return play(state, playback.gesture());
    }

    private PlayState play(AnimationState<GeckoNpc> state, String name) {
        Animation animation = name.isEmpty() ? null : model.baked.getAnimation(name);
        if (animation == null) {
            return PlayState.STOP;
        }
        boolean loops = state.getController() == base ? animation.loopType() != Animation.LoopType.HOLD_ON_LAST_FRAME
                : animation.loopType() == Animation.LoopType.LOOP;
        return state.setAndContinue(loops ? RawAnimation.begin().thenLoop(name) : RawAnimation.begin().thenPlayAndHold(name));
    }

    private void quiet(AnimationController<GeckoNpc> controller) {
        controller.setSoundKeyframeHandler(event -> sound(event.getKeyframeData().getSound()));
        controller.setParticleKeyframeHandler(event -> {
        });
        controller.setCustomInstructionKeyframeHandler(event -> {
        });
    }

    private void sound(String text) {
        ResourceLocation id = ResourceLocation.tryParse(text.split("\\|")[0].trim());
        if (id != null) {
            BuiltInRegistries.SOUND_EVENT.getOptional(id).ifPresent(sound -> npc.level().playLocalSound(npc.getX(), npc.getY(), npc.getZ(), sound,
                    SoundSource.NEUTRAL, 1f, 1f, false));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(base);
        controllers.add(gesture);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public boolean shouldPlayAnimsWhileGamePaused() {
        return true;
    }

    @Override
    public double getBoneResetTime() {
        return model.definition.blendTicks();
    }

    @Override
    public double getTick(Object object) {
        return playback.ticks();
    }
}
