package com.craisinlord.talkbox.compat.iceandfire;

import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mixin.common.MobGoalsAccessor;
import com.iafenvoy.iceandfire.entity.DragonBaseEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

final class DragonFlight implements AbilityHooks.Flight {
    private static final int RIDEABLE_AGE_DAYS = 75;
    private static final int MIN_AGE_DAYS = 50;
    private static final double SLOW_DOWN_DISTANCE = 8.0;
    private static final double CLIMB_HEIGHT = 3.0;
    private static final double LAND_RADIUS = 3.0;
    private static final float MAX_PITCH = 40.0F;

    @Override
    public boolean handles(Entity mount) {
        return mount instanceof DragonBaseEntity;
    }

    @Override
    public void prepare(Mob mount, LivingEntity rider) {
        DragonBaseEntity dragon = (DragonBaseEntity) mount;
        if (dragon.getAgeInDays() < MIN_AGE_DAYS) {
            dragon.setAgeInDays(RIDEABLE_AGE_DAYS);
        }
        dragon.setAgingDisabled(true);
        dragon.setTame(true, false);
        dragon.setOwnerUUID(rider.getUUID());
        dragon.setOrderedToSit(false);
        dragon.setInSittingPose(false);
        dragon.setCommand(0);
        tame(dragon, rider);
    }

    private static void tame(DragonBaseEntity dragon, LivingEntity rider) {
        if (!rider.getUUID().equals(dragon.getOwnerUUID())) {
            dragon.setTame(true, false);
            dragon.setOwnerUUID(rider.getUUID());
        }
        MobGoalsAccessor goals = (MobGoalsAccessor) dragon;
        if (!goals.talkbox$goalSelector().getAvailableGoals().isEmpty()) {
            goals.talkbox$goalSelector().removeAllGoals(goal -> true);
        }
        if (!goals.talkbox$targetSelector().getAvailableGoals().isEmpty()) {
            goals.talkbox$targetSelector().removeAllGoals(goal -> true);
        }
        dragon.hasHomePosition = false;
        if (dragon.getTarget() == rider) {
            dragon.setTarget(null);
        }
    }

    @Override
    public void steer(Mob mount, LivingEntity rider, Vec3 target, double speed, boolean land) {
        DragonBaseEntity dragon = (DragonBaseEntity) mount;
        tame(dragon, rider);
        Vec3 delta = target.subtract(dragon.position());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F;
        if (land && horizontal < LAND_RADIUS) {
            dragon.up(false);
            rider.zza = 0.0F;
            if (dragon.onGround()) {
                dragon.down(false);
                dragon.setFlying(false);
                dragon.setHovering(false);
            } else {
                dragon.down(true);
            }
            return;
        }
        if (!dragon.isFlying() && !dragon.isHovering()) {
            dragon.setHovering(true);
        }
        float pitch = (float) Mth.clamp(-Mth.atan2(delta.y, Math.max(1.0, horizontal)) * Mth.RAD_TO_DEG, -MAX_PITCH, MAX_PITCH);
        face(rider, yaw, pitch);
        dragon.up(delta.y > CLIMB_HEIGHT && horizontal < SLOW_DOWN_DISTANCE);
        dragon.down(delta.y < -CLIMB_HEIGHT && horizontal < SLOW_DOWN_DISTANCE);
        double pace = horizontal > SLOW_DOWN_DISTANCE ? 1.0 : 0.25 + 0.75 * horizontal / SLOW_DOWN_DISTANCE;
        rider.zza = (float) Mth.clamp(speed * pace, 0.0, 1.0);
        rider.xxa = 0.0F;
    }

    @Override
    public void hover(Mob mount, LivingEntity rider) {
        DragonBaseEntity dragon = (DragonBaseEntity) mount;
        tame(dragon, rider);
        rider.zza = 0.0F;
        rider.xxa = 0.0F;
        dragon.up(false);
        dragon.down(false);
        if (!dragon.onGround() && !dragon.isHovering()) {
            dragon.setHovering(true);
        }
    }

    @Override
    public boolean breathe(Mob mount, LivingEntity rider, Entity target) {
        DragonBaseEntity dragon = (DragonBaseEntity) mount;
        if (target == null || !target.isAlive() || target == rider) {
            dragon.setBreathingFire(false);
            dragon.fireBreathTicks = 0;
            return false;
        }
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.5, 0);
        dragon.getLookControl().setLookAt(aim.x, aim.y, aim.z);
        dragon.setBreathingFire(true);
        dragon.breathAttack(aim.x, aim.y, aim.z, false);
        return true;
    }

    private static void face(LivingEntity rider, float yaw, float pitch) {
        rider.setYRot(yaw);
        rider.setXRot(pitch);
        rider.setYHeadRot(yaw);
        rider.setYBodyRot(yaw);
        rider.yRotO = yaw;
        rider.xRotO = pitch;
    }
}
