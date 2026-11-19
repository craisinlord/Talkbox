package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.core.npc.model.ModelPlayback;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.LoopType;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.state.AnimationTest;
import com.geckolib.cache.animation.Animation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

final class GeckoNpc implements GeoAnimatable {
    final GeckoNpcModel model;
    final ModelPlayback playback;
    final TalkboxNpcEntity npc;
    private final AnimationController<GeckoNpc> base;
    private final AnimationController<GeckoNpc> gesture;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this, false);
    private int gesturePlays;
    int light;

    GeckoNpc(GeckoNpcModel model, TalkboxNpcEntity npc, long now) {
        this.model = model;
        this.npc = npc;
        this.playback = new ModelPlayback(model.definition, model.animations, model::clip, now);
        base = new AnimationController<>("base", 0, this::playBase);
        gesture = new AnimationController<>("gesture", 0, this::playGesture);
        quiet(base);
        quiet(gesture);
    }

    void update(ModelPlayback.Frame frame) {
        base.setTransitionTicks(base.getCurrentRawAnimation() == null ? 0 : model.definition.blendTicks());
        String before = playback.gesture();
        playback.update(frame);
        String now = playback.gesture();
        if (gesturePlays != playback.gesturePlays()) {
            gesturePlays = playback.gesturePlays();
            boolean blends = playback.gestureReplaced() && !now.equals(before);
            gesture.setTransitionTicks(blends ? model.definition.blendTicks() : 0);
            if (!blends) {
                gesture.reset();
            }
        } else if (now.isEmpty() && !before.isEmpty()) {
            gesture.reset();
        }
    }

    private PlayState playBase(AnimationTest<GeckoNpc> test) {
        Animation animation = animation(playback.base());
        return animation == null ? PlayState.STOP : play(test, animation, animation.loopType() != LoopType.HOLD_ON_LAST_FRAME);
    }

    private PlayState playGesture(AnimationTest<GeckoNpc> test) {
        Animation animation = animation(playback.gesture());
        return animation == null ? PlayState.STOP : play(test, animation, animation.loopType() == LoopType.LOOP);
    }

    private Animation animation(String name) {
        return name.isEmpty() ? null : model.baked.getAnimation(name);
    }

    private static PlayState play(AnimationTest<GeckoNpc> test, Animation animation, boolean loops) {
        return test.setAndContinue(loops ? RawAnimation.begin().thenLoop(animation.name()) : RawAnimation.begin().thenPlayAndHold(animation.name()));
    }

    private void quiet(AnimationController<GeckoNpc> controller) {
        controller.setSoundKeyframeHandler(event -> sound(event.keyframeData().getSound()));
        controller.setParticleKeyframeHandler(event -> {
        });
        controller.setCustomInstructionKeyframeHandler(event -> {
        });
    }

    private void sound(String text) {
        Identifier id = Identifier.tryParse(text.split("\\|")[0].trim());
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
}
