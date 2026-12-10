package com.craisinlord.talkbox.core.combat;

import java.util.Locale;

public enum CombatSide {
    PLAYER,
    HOSTILE;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public CombatSide opposite() {
        return this == PLAYER ? HOSTILE : PLAYER;
    }

    public static CombatSide byName(String name) {
        for (CombatSide side : values()) {
            if (side.serializedName().equals(name)) {
                return side;
            }
        }
        return null;
    }
}
