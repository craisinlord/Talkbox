package com.craisinlord.talkbox.core.ability;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public enum SpellTarget {
    ENEMY, ALLY, SELF;

    public static final List<String> NAMES = Arrays.stream(values()).map(SpellTarget::serializedName).toList();

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SpellTarget byName(String name) {
        for (SpellTarget target : values()) {
            if (target.serializedName().equals(name)) {
                return target;
            }
        }
        return null;
    }
}
