package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class AllyDamage {
    private AllyDamage() {}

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
}
