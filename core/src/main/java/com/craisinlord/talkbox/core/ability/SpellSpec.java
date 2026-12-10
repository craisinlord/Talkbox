package com.craisinlord.talkbox.core.ability;

import java.util.Objects;

public record SpellSpec(SpellCast cast, int cooldownTicks, SpellTarget target, double range, double healthBelow) {
    public static final int DEFAULT_COOLDOWN_TICKS = 100;

    public SpellSpec {
        Objects.requireNonNull(cast, "cast");
        target = target == null ? SpellTarget.ENEMY : target;
        cooldownTicks = Math.max(1, cooldownTicks);
        healthBelow = healthBelow <= 0 || healthBelow > 1 ? 1 : healthBelow;
    }

    public boolean wantsHurt() {
        return healthBelow < 1;
    }
}
