package com.craisinlord.talkbox.core.combat;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public enum CombatRole {
    MELEE(16),
    RANGED(24),
    CASTER(24),
    GUARD(12),
    SUPPORT(16);

    public static final List<String> NAMES = Arrays.stream(values()).map(CombatRole::serializedName).toList();

    private final double defaultRange;

    CombatRole(double defaultRange) {
        this.defaultRange = defaultRange;
    }

    public double defaultRange() {
        return defaultRange;
    }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean shoots() {
        return this == RANGED || this == CASTER;
    }

    public boolean closesIn() {
        return this == MELEE || this == GUARD;
    }

    public static CombatRole byName(String name) {
        for (CombatRole role : values()) {
            if (role.serializedName().equals(name)) {
                return role;
            }
        }
        return null;
    }
}
