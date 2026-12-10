package com.craisinlord.talkbox.fabric;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

public final class TargetVetoes {
    private static final List<BiPredicate<Mob, LivingEntity>> VETOES = new CopyOnWriteArrayList<>();

    private TargetVetoes() {}

    public static void add(BiPredicate<Mob, LivingEntity> veto) {
        VETOES.add(veto);
    }

    public static boolean vetoes(Mob mob, LivingEntity target) {
        if (target == null || VETOES.isEmpty()) {
            return false;
        }
        for (BiPredicate<Mob, LivingEntity> veto : VETOES) {
            if (veto.test(mob, target)) {
                return true;
            }
        }
        return false;
    }
}
