package com.craisinlord.talkbox.compat.bettercombat;

import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.server.EntityActions;
import java.util.Map;
import java.util.WeakHashMap;
import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.logic.PlayerAttackHelper;
import net.bettercombat.logic.WeaponRegistry;
import net.bettercombat.utils.SoundHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class WeaponMelee implements AbilityHooks.Melee {
    private static final double KNOCKBACK = 0.4;
    private static final int MAX_SWEEP = 4;
    private static final double BASE_RANGE = 3.0;

    private final Map<LivingEntity, Integer> combos = new WeakHashMap<>();

    @Override
    public double reach(LivingEntity attacker, ItemStack weapon) {
        WeaponAttributes attributes = attributes(weapon);
        return attributes == null ? 0.0 : range(attributes);
    }

    @Override
    public boolean attack(LivingEntity attacker, ItemStack weapon, Entity target, float damage) {
        if (!(attacker.level() instanceof ServerLevel level)) {
            return false;
        }
        WeaponAttributes attributes = attributes(weapon);
        if (attributes == null || attributes.attacks() == null || attributes.attacks().length == 0) {
            return false;
        }
        WeaponAttributes.Attack[] attacks = attributes.attacks();
        int index;
        synchronized (combos) {
            index = combos.getOrDefault(attacker, 0) % attacks.length;
            combos.put(attacker, index + 1);
        }
        WeaponAttributes.Attack attack = attacks[index];
        if (attacker instanceof TalkboxNpcEntity npc && attack.animation() != null) {
            npc.playAnimation(attack.animation());
        }
        if (attack.swingSound() != null && attack.swingSound().id() != null) {
            SoundHelper.playSound(level, attacker, attack.swingSound());
        }
        float dealt = (float) (damage * (attack.damageMultiplier() > 0 ? attack.damageMultiplier() : 1.0));
        double range = range(attributes) * (attack.rangeMultiplier() > 0 ? attack.rangeMultiplier() : 1.0);
        DamageSource source = attacker.damageSources().mobAttack(attacker);
        strike(level, attacker, weapon, target, source, dealt, attack);
        double angle = attack.angle();
        if (angle > 0 && range > 0) {
            Vec3 facing = Vec3.directionFromRotation(0.0F, attacker.getYRot());
            AABB area = attacker.getBoundingBox().inflate(range, 1.0, range);
            int swept = 0;
            for (Entity other : level.getEntities(attacker, area, e -> e != target && e instanceof LivingEntity && foe(attacker, e))) {
                if (swept >= MAX_SWEEP) {
                    break;
                }
                Vec3 toOther = other.position().subtract(attacker.position()).multiply(1.0, 0.0, 1.0);
                if (toOther.lengthSqr() > range * range || toOther.lengthSqr() < 1.0E-4) {
                    continue;
                }
                double between = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, toOther.normalize().dot(facing)))));
                if (between <= angle * 0.5 && strike(level, attacker, weapon, other, source, dealt, attack)) {
                    swept++;
                }
            }
        }
        return true;
    }

    private static boolean foe(LivingEntity attacker, Entity other) {
        return attacker instanceof TalkboxNpcEntity npc && npc.combat().engaged() ? npc.combat().strikes(other) : other.isAlive() && other instanceof Enemy;
    }

    private static boolean strike(ServerLevel level, LivingEntity attacker, ItemStack weapon, Entity victim, DamageSource source, float damage, WeaponAttributes.Attack attack) {
        if (!victim.hurtServer(level, source, damage)) {
            return false;
        }
        if (victim instanceof LivingEntity living) {
            EntityActions.knockback(living, KNOCKBACK, attacker.getX() - living.getX(), attacker.getZ() - living.getZ(), source, damage);
            WeaponEffects.apply(attacker, weapon, living, source);
        }
        if (attack.impactSound() != null && attack.impactSound().id() != null) {
            SoundHelper.playSound(level, victim, attack.impactSound());
        }
        return true;
    }

    private static double range(WeaponAttributes attributes) {
        return PlayerAttackHelper.combineAttackRange(attributes, BASE_RANGE);
    }

    private static WeaponAttributes attributes(ItemStack weapon) {
        if (weapon == null || weapon.isEmpty()) {
            return null;
        }
        return WeaponRegistry.getAttributes(weapon);
    }
}
