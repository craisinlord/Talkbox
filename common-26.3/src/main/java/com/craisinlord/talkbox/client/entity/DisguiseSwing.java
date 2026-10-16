package com.craisinlord.talkbox.client.entity;

import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;

final class DisguiseSwing {
    private DisguiseSwing() {}

    static void apply(EntityRenderState state, float progress) {
        if (state instanceof ArmedEntityRenderState armed) {
            armed.currentSwing = new LivingEntity.SwingDescription(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, SwingAnimation.DEFAULT.duration());
            armed.swingAnimation = progress;
        }
    }
}
