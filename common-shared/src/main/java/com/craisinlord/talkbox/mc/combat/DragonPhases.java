package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.core.combat.DragonTactics;
import java.util.Map;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;

public final class DragonPhases {
    private static final Map<EnderDragonPhase<?>, String> NAMES = Map.ofEntries(
            Map.entry(EnderDragonPhase.HOLDING_PATTERN, DragonTactics.HOLDING),
            Map.entry(EnderDragonPhase.STRAFE_PLAYER, DragonTactics.STRAFING),
            Map.entry(EnderDragonPhase.LANDING_APPROACH, DragonTactics.LANDING_APPROACH),
            Map.entry(EnderDragonPhase.LANDING, DragonTactics.LANDING),
            Map.entry(EnderDragonPhase.TAKEOFF, DragonTactics.TAKEOFF),
            Map.entry(EnderDragonPhase.SITTING_FLAMING, DragonTactics.SITTING_FLAMING),
            Map.entry(EnderDragonPhase.SITTING_SCANNING, DragonTactics.SITTING_SCANNING),
            Map.entry(EnderDragonPhase.SITTING_ATTACKING, DragonTactics.SITTING_ATTACKING),
            Map.entry(EnderDragonPhase.CHARGING_PLAYER, DragonTactics.CHARGING),
            Map.entry(EnderDragonPhase.DYING, DragonTactics.DYING),
            Map.entry(EnderDragonPhase.HOVERING, DragonTactics.HOVERING));

    private DragonPhases() {}

    public static String name(EnderDragon dragon) {
        return NAMES.getOrDefault(dragon.getPhaseManager().getCurrentPhase().getPhase(), DragonTactics.HOLDING);
    }
}
