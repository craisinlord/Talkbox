package com.craisinlord.talkbox.mc.server;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;

public final class EntityActions {
    private EntityActions() {}

    public static void setInvulnerable(Entity entity, boolean value) {
        entity.setPermanentlyInvulnerable(value);
    }

    public static boolean isInvulnerable(Entity entity) {
        return entity.isPermanentlyInvulnerable();
    }

    public static void swing(LivingEntity living) {
        living.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
    }

    public static void knockback(LivingEntity living, double strength, double x, double z, DamageSource source, float damage) {
        living.knockback(strength, x, z, source, damage);
    }
}
