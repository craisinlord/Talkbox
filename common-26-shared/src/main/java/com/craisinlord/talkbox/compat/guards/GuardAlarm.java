package com.craisinlord.talkbox.compat.guards;

import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.mc.ability.AbilityTags;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

public final class GuardAlarm {
    private static final double CALL_RADIUS = 16.0;

    private final Predicate<Entity> guard;

    public GuardAlarm(Predicate<Entity> guard) {
        this.guard = guard;
    }

    public boolean spares(Entity attacker, Entity target) {
        return guard.test(attacker) && friendly(target);
    }

    public void damaged(LivingEntity victim, DamageSource source) {
        if (victim.level().isClientSide() || !(source.getEntity() instanceof LivingEntity attacker) || attacker == victim) {
            return;
        }
        if (hostile(attacker) && !guard.test(victim)) {
            call(attacker, victim);
        } else if (hostile(victim) && attacker instanceof Player) {
            call(victim, attacker);
        } else if (friendly(victim) && !(attacker instanceof Player) && !friendly(attacker)) {
            call(attacker, victim);
        }
    }

    private void call(LivingEntity foe, Entity near) {
        for (Mob found : near.level().getEntitiesOfClass(Mob.class, near.getBoundingBox().inflate(CALL_RADIUS), guard::test)) {
            LivingEntity current = found.getTarget();
            if (current == null || !current.isAlive()) {
                found.setTarget(foe);
            }
        }
    }

    private static boolean hostile(Entity entity) {
        TalkboxNpcEntity npc = owner(entity);
        return npc != null && npc.combat().side() == CombatSide.HOSTILE && !npc.combat().downed();
    }

    private static boolean friendly(Entity entity) {
        if (entity == null) {
            return false;
        }
        TalkboxNpcEntity npc = owner(entity);
        if (npc != null) {
            return npc.combat().side() != CombatSide.HOSTILE;
        }
        return entity.entityTags().contains(AbilityTags.MOUNT) || entity.entityTags().contains(AbilityTags.PET);
    }

    private static TalkboxNpcEntity owner(Entity entity) {
        if (entity instanceof TalkboxNpcEntity npc) {
            return npc;
        }
        if (entity != null && entity.entityTags().contains(AbilityTags.MOUNT) && entity.getFirstPassenger() instanceof TalkboxNpcEntity rider) {
            return rider;
        }
        return null;
    }
}
