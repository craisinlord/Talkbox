package com.craisinlord.talkbox.compat.combatroll;

import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.mc.combat.NpcCombat;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.combat_roll.api.RollInvulnerable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class CombatRollDodge {
    public static final String ANIMATION = "combat_roll:roll";
    private static final ResourceLocation SOUND = ResourceLocation.fromNamespaceAndPath("combat_roll", "roll");
    private static final float CHANCE = 0.3f;
    private static final int COOLDOWN_TICKS = 80;
    private static final int INVULNERABLE_TICKS = 6;
    private static final double SPEED = 0.9;
    private static final double SPREAD_DEGREES = 50.0;
    private static final Map<TalkboxNpcEntity, Long> NEXT_ROLL = new WeakHashMap<>();

    private CombatRollDodge() {}

    public static boolean dodges(Entity entity, DamageSource source) {
        if (!(entity instanceof TalkboxNpcEntity npc) || npc.level().isClientSide() || !canRoll(npc)) {
            return false;
        }
        Entity from = source.getDirectEntity();
        if (from == null || source.getEntity() == null) {
            return false;
        }
        long now = npc.level().getGameTime();
        Long next = NEXT_ROLL.get(npc);
        if (next != null && now < next) {
            return false;
        }
        if (npc.getRandom().nextFloat() >= CHANCE) {
            return false;
        }
        NEXT_ROLL.put(npc, now + COOLDOWN_TICKS);
        roll(npc, from.position());
        return true;
    }

    private static boolean canRoll(TalkboxNpcEntity npc) {
        NpcCombat combat = npc.combat();
        if (!combat.engaged() || combat.downed() || npc.isPassenger() || !npc.onGround()) {
            return false;
        }
        CombatSpec spec = combat.orders().spec();
        return spec.combatRoll();
    }

    private static void roll(TalkboxNpcEntity npc, Vec3 from) {
        Vec3 away = new Vec3(npc.getX() - from.x, 0, npc.getZ() - from.z);
        if (away.lengthSqr() < 1.0E-4) {
            away = Vec3.directionFromRotation(0, npc.getYRot()).reverse();
        }
        double turn = Math.toRadians((npc.getRandom().nextDouble() * 2 - 1) * SPREAD_DEGREES);
        Vec3 direction = away.normalize().yRot((float) turn).scale(SPEED);
        npc.setDeltaMovement(direction.x, 0.1, direction.z);
        npc.hurtMarked = true;
        npc.setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
        npc.yBodyRot = npc.getYRot();
        ((RollInvulnerable) npc).setRollInvulnerableTicks(INVULNERABLE_TICKS);
        npc.playAnimation(ANIMATION);
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(SOUND);
        if (sound != null) {
            npc.level().playSound(null, npc.getX(), npc.getY(), npc.getZ(), sound, SoundSource.NEUTRAL, 1.0f, 1.0f);
        }
    }
}
