package com.craisinlord.talkbox.core.combat;

import java.util.Set;

public final class DragonTactics {
    public enum Focus { CRYSTALS, DRAGON, GUARD, SUPPORT }

    public static final String HOLDING = "holding_pattern";
    public static final String STRAFING = "strafe_player";
    public static final String LANDING_APPROACH = "landing_approach";
    public static final String LANDING = "landing";
    public static final String TAKEOFF = "takeoff";
    public static final String SITTING_FLAMING = "sitting_flaming";
    public static final String SITTING_SCANNING = "sitting_scanning";
    public static final String SITTING_ATTACKING = "sitting_attacking";
    public static final String CHARGING = "charging_player";
    public static final String DYING = "dying";
    public static final String HOVERING = "hover";
    public static final Set<String> PERCHED = Set.of(LANDING, SITTING_FLAMING, SITTING_SCANNING, SITTING_ATTACKING);
    public static final double BREATH_MARGIN = 2.0;
    public static final double CHARGE_DANGER = 10.0;
    public static final double CRYSTAL_RANGE = 96.0;
    public static final int CRYSTAL_SHOTS_BEFORE_SKIP = 6;

    private DragonTactics() {}

    public static boolean perched(String phase) {
        return phase != null && PERCHED.contains(phase);
    }

    public static boolean charging(String phase) {
        return CHARGING.equals(phase);
    }

    public static Focus focus(CombatRole role, String phase, int crystalsLeft) {
        switch (role) {
            case RANGED:
            case CASTER:
                return crystalsLeft > 0 ? Focus.CRYSTALS : Focus.DRAGON;
            case MELEE:
                return perched(phase) ? Focus.DRAGON : Focus.GUARD;
            case SUPPORT:
                return Focus.SUPPORT;
            default:
                return Focus.GUARD;
        }
    }

    public static boolean inBreath(double distanceToCloud, double cloudRadius) {
        return distanceToCloud <= cloudRadius + BREATH_MARGIN;
    }

    public static boolean inChargePath(String phase, double distanceToDragon) {
        return charging(phase) && distanceToDragon <= CHARGE_DANGER;
    }
}
