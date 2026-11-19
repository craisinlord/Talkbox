package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.core.npc.model.ModelAnimations;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.util.RenderUtils;

final class GeckoGestures {
    private static final String CONTROLLER = "talkbox_gesture";
    private static final int BLEND_TICKS = 5;

    private GeckoGestures() {}

    static boolean play(Entity disguise, String gesture) {
        if (!(disguise instanceof GeoEntity geo)) {
            return false;
        }
        String animation = animation(disguise, gesture);
        if (animation.isEmpty()) {
            return false;
        }
        controller(geo, disguise).triggerableAnim(animation, RawAnimation.begin().thenPlay(animation)).tryTriggerAnimation(animation);
        return true;
    }

    static void stop(Entity disguise) {
        if (disguise instanceof GeoEntity geo) {
            geo.getAnimatableInstanceCache().getManagerForId(disguise.getId()).stopTriggeredAnimation(CONTROLLER, null);
        }
    }

    private static AnimationController<GeoEntity> controller(GeoEntity geo, Entity disguise) {
        AnimatableManager<GeoEntity> manager = geo.getAnimatableInstanceCache().getManagerForId(disguise.getId());
        AnimationController<GeoEntity> controller = manager.getAnimationControllers().get(CONTROLLER);
        if (controller == null) {
            controller = new AnimationController<>(geo, CONTROLLER, BLEND_TICKS, state -> PlayState.STOP);
            manager.addController(controller);
        }
        return controller;
    }

    @SuppressWarnings("unchecked")
    private static String animation(Entity disguise, String gesture) {
        GeoModel<GeoAnimatable> model = (GeoModel<GeoAnimatable>) RenderUtils.getGeoModelForEntity(disguise);
        if (model == null) {
            return "";
        }
        BakedAnimations baked = GeckoLibCache.getBakedAnimations().get(model.getAnimationResource((GeoAnimatable) disguise));
        return baked == null ? "" : ModelAnimations.unnamed(baked.animations().keySet()).gesture(gesture);
    }
}
