package com.craisinlord.talkbox.mc.server;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class EntityActions {
    private EntityActions() {}

    public static void setInvulnerable(Entity entity, boolean value) {
        entity.setInvulnerable(value);
    }

    public static boolean isInvulnerable(Entity entity) {
        return entity.isInvulnerable();
    }

    public static void swing(LivingEntity living) {
        living.swing(InteractionHand.MAIN_HAND, true);
    }
}
