package com.craisinlord.talkbox.compat.geckolib;

import com.craisinlord.talkbox.core.npc.model.ModelAnimations;
import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.cache.GeckoLibResources;
import com.geckolib.cache.animation.BakedAnimations;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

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
        return controller(geo, disguise).triggerableAnim(animation, RawAnimation.begin().thenPlay(animation)).triggerAnimation(animation);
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
            controller = new AnimationController<>(CONTROLLER, BLEND_TICKS, test -> PlayState.STOP);
            controller.additiveAnimations();
            manager.addController(controller);
        }
        return controller;
    }

    @SuppressWarnings("unchecked")
    private static String animation(Entity disguise, String gesture) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(disguise) instanceof GeoEntityRenderer<?, ?> renderer)) {
            return "";
        }
        GeoModel<GeoAnimatable> model = (GeoModel<GeoAnimatable>) (GeoModel<?>) renderer.getGeoModel();
        BakedAnimations baked = GeckoLibResources.getBakedAnimations().cache().get(model.getAnimationResource((GeoAnimatable) disguise));
        return baked == null ? "" : ModelAnimations.unnamed(baked.animations().keySet()).gesture(gesture);
    }
}
