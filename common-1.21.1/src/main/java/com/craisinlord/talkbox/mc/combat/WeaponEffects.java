package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.slf4j.LoggerFactory;

public final class WeaponEffects {
    private static boolean warned;

    private WeaponEffects() {}

    public static boolean spares(DamageSource source, LivingEntity victim) {
        Entity attacker = source.getEntity();
        return attacker != null && (npcSpares(attacker, victim) || riderSpares(attacker, victim));
    }

    public static boolean riderSpares(Entity mount, Entity victim) {
        for (Entity rider : mount.getPassengers()) {
            if (rider == victim && rider instanceof TalkboxNpcEntity || npcSpares(rider, victim)) {
                return true;
            }
        }
        return false;
    }

    public static boolean npcRides(Entity mount) {
        for (Entity rider : mount.getPassengers()) {
            if (rider instanceof TalkboxNpcEntity) {
                return true;
            }
        }
        return false;
    }

    private static boolean npcSpares(Entity attacker, Entity victim) {
        return attacker instanceof TalkboxNpcEntity npc && npc.combat().engaged() && npc.combat().spares(victim);
    }

    public static void apply(LivingEntity attacker, ItemStack weapon, LivingEntity victim, DamageSource source) {
        if (weapon.isEmpty() || !(attacker.level() instanceof ServerLevel level)) {
            return;
        }
        EnchantmentHelper.doPostAttackEffects(level, victim, source);
        try {
            weapon.getItem().hurtEnemy(weapon, victim, attacker);
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LoggerFactory.getLogger("Talkbox").warn("The on-hit effect of {} failed for an NPC; more failures are not logged", weapon, e);
            }
        }
    }
}
