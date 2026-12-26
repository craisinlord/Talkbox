package com.craisinlord.talkbox.compat.fightclub;

import com.craisinlord.fightclub.api.FightClubApi;
import com.craisinlord.fightclub.api.WeaponType;
import com.craisinlord.fightclub.combat.CombatSounds;
import com.craisinlord.fightclub.combat.DaggerProjectile;
import com.craisinlord.fightclub.combat.WeaponSpec;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class FightClubMoves implements AbilityHooks.Moves {
    static final String SPIN_ANIMATION = "bettercombat:two_handed_spin";
    private static final int SPIN_FOES = 2;
    private static final int SPIN_COOLDOWN_TICKS = 100;
    private static final int THROW_COOLDOWN_TICKS = 80;
    private static final double THROW_MIN = 4.0;
    private static final double THROW_MAX = 14.0;
    private static final double THROW_LIFT = 0.025;
    private static final float THROW_SPEED = 2.2F;
    private static final float THROW_SPREAD = 2.0F;
    private static final int SPIN_PARTICLES = 8;

    private final Map<LivingEntity, Long> ready = new WeakHashMap<>();

    @Override
    public boolean open(LivingEntity attacker, ItemStack weapon, Entity target, float damage, Predicate<Entity> foes) {
        if (!(attacker.level() instanceof ServerLevel level) || !(target instanceof LivingEntity victim) || !isReady(attacker)) {
            return false;
        }
        WeaponType type = FightClubApi.weaponType(weapon).orElse(null);
        WeaponSpec spec = FightClubApi.spec(weapon).orElse(null);
        if (type == null || spec == null) {
            return false;
        }
        return switch (type) {
            case LONGSWORD -> spin(level, attacker, weapon, victim, spec, damage, foes);
            case DAGGER -> throwDagger(level, attacker, weapon, victim, spec);
            default -> false;
        };
    }

    @Override
    public void landed(LivingEntity attacker, ItemStack weapon, Entity target, float damage, Predicate<Entity> foes) {
        if (!(attacker.level() instanceof ServerLevel level) || FightClubApi.weaponType(weapon).orElse(null) != WeaponType.SPEAR) {
            return;
        }
        WeaponSpec spec = FightClubApi.spec(weapon).orElse(null);
        if (spec == null || spec.penetrationCount() <= 0) {
            return;
        }
        Vec3 from = attacker.getEyePosition();
        Vec3 to = target.getBoundingBox().getCenter().subtract(from).normalize().scale(spec.reach()).add(from);
        double width = Math.max(0.25, spec.thrustWidth());
        List<Entity> behind = level.getEntities(attacker, new AABB(from, to).inflate(width + 1.0),
                e -> e != target && e instanceof LivingEntity && foes.test(e) && e.getBoundingBox().inflate(width).clip(from, to).isPresent());
        behind.sort(Comparator.comparingDouble(attacker::distanceToSqr));
        DamageSource source = attacker.damageSources().mobAttack(attacker);
        for (Entity pierced : behind.subList(0, Math.min(spec.penetrationCount(), behind.size()))) {
            if (pierced.invulnerableTime <= 10 && pierced.hurt(source, damage)) {
                WeaponEffects.apply(attacker, weapon, (LivingEntity) pierced, source);
                level.sendParticles(ParticleTypes.CRIT, pierced.getX(), pierced.getY(0.6), pierced.getZ(), 5, 0.2, 0.2, 0.2, 0.2);
            }
        }
    }

    private boolean spin(ServerLevel level, LivingEntity attacker, ItemStack weapon, LivingEntity target, WeaponSpec spec, float damage, Predicate<Entity> foes) {
        double radius = spec.spinRadius();
        if (radius <= 0 || spec.chargeDamage() <= 0 || attacker.isPassenger() || gap(attacker, target) > radius) {
            return false;
        }
        List<Entity> caught = level.getEntities(attacker, attacker.getBoundingBox().inflate(radius, 1.0, radius),
                e -> e instanceof LivingEntity && (e == target || foes.test(e)) && gap(attacker, e) <= radius);
        if (caught.size() < SPIN_FOES) {
            return false;
        }
        rest(attacker, Math.max(SPIN_COOLDOWN_TICKS, spec.spinCooldownTicks()));
        attacker.swing(InteractionHand.MAIN_HAND);
        if (attacker instanceof TalkboxNpcEntity npc) {
            npc.playAnimation(SPIN_ANIMATION);
        }
        sound(level, attacker, CombatSounds.LONGSWORD_SPIN);
        for (int i = 0; i < SPIN_PARTICLES; i++) {
            double angle = i * 2 * Math.PI / SPIN_PARTICLES;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, attacker.getX() + Math.cos(angle) * radius * 0.5, attacker.getY(0.5),
                    attacker.getZ() + Math.sin(angle) * radius * 0.5, 1, 0, 0, 0, 0);
        }
        float dealt = damage * spec.chargeDamage() / Math.max(1.0F, spec.attackDamage());
        DamageSource source = attacker.damageSources().mobAttack(attacker);
        for (Entity other : caught) {
            LivingEntity living = (LivingEntity) other;
            if (living.hurt(source, dealt)) {
                living.knockback(spec.chargeKnockback(), attacker.getX() - living.getX(), attacker.getZ() - living.getZ());
                WeaponEffects.apply(attacker, weapon, living, source);
            }
        }
        return true;
    }

    private boolean throwDagger(ServerLevel level, LivingEntity attacker, ItemStack weapon, LivingEntity target, WeaponSpec spec) {
        double distance = attacker.distanceTo(target);
        if (!spec.throwing() || distance < THROW_MIN || distance > THROW_MAX || !attacker.hasLineOfSight(target)) {
            return false;
        }
        rest(attacker, THROW_COOLDOWN_TICKS);
        float speed = Math.min(THROW_SPEED, spec.throwVelocity());
        DaggerProjectile dagger = new DaggerProjectile(level, attacker, weapon.copyWithCount(1));
        double dx = target.getX() - attacker.getX();
        double dy = target.getY(0.5) - dagger.getY();
        double dz = target.getZ() - attacker.getZ();
        double flight = Math.sqrt(dx * dx + dz * dz) / speed;
        dagger.shoot(dx, dy + THROW_LIFT * flight * flight, dz, speed, THROW_SPREAD);
        level.addFreshEntity(dagger);
        attacker.swing(InteractionHand.MAIN_HAND);
        sound(level, attacker, CombatSounds.DAGGER_THROW);
        return true;
    }

    private boolean isReady(LivingEntity attacker) {
        Long at = ready.get(attacker);
        return at == null || attacker.level().getGameTime() >= at;
    }

    private void rest(LivingEntity attacker, int ticks) {
        ready.put(attacker, attacker.level().getGameTime() + ticks);
    }

    private static double gap(Entity a, Entity b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz) - (a.getBbWidth() + b.getBbWidth()) * 0.5;
    }

    static void sound(ServerLevel level, LivingEntity at, SoundEvent sound) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.NEUTRAL, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
    }
}
