package com.craisinlord.talkbox.core.behavior;

import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Objects;

public record RespawnRule(int delayTicks, boolean dawn, PlaceRef at, Condition when, int max, boolean dropEquipment) {
    public static final int DEFAULT_DELAY_TICKS = 1_200;
    public static final RespawnRule DEFAULT = new RespawnRule(DEFAULT_DELAY_TICKS, false, PlaceRef.HOME, Condition.ALWAYS, 0, false);

    public RespawnRule {
        Objects.requireNonNull(at, "at");
        when = when == null ? Condition.ALWAYS : when;
    }

    public boolean atDeath() {
        return at instanceof PlaceRef.Here;
    }

    public boolean usedUp(int lives) {
        return max > 0 && lives >= max;
    }
}
