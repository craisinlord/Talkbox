package com.craisinlord.talkbox.core.behavior;

import java.util.Locale;

public enum Then {
    STAY,
    RESUME,
    HOME;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Then byName(String name) {
        for (Then then : values()) {
            if (then.serializedName().equals(name)) {
                return then;
            }
        }
        return null;
    }
}
