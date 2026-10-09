package com.craisinlord.talkbox.mc.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.npc.NpcDamageRule;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class NpcDamage {
    private static final float LAST_HEALTH = 1.0F;

    private NpcDamage() {}

    public static float scale(LivingEntity entity, DamageSource source, float amount) {
        return rule(entity, source).scale(amount);
    }

    public static boolean keepAlive(LivingEntity entity, DamageSource source) {
        if (rule(entity, source).canDie()) {
            return false;
        }
        entity.setHealth(LAST_HEALTH);
        return true;
    }

    private static NpcDamageRule rule(LivingEntity entity, DamageSource source) {
        if (entity instanceof Player || !Talkbox.isInitialized() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.isCreativePlayer()) {
            return NpcDamageRule.NONE;
        }
        return Talkbox.runtime().damageRule(entity);
    }
}
