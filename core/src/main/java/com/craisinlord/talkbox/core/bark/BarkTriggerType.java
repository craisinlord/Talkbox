package com.craisinlord.talkbox.core.bark;

import java.util.Locale;
import java.util.Optional;

public enum BarkTriggerType {
    PROXIMITY,
    IDLE,
    HIT,
    ITEM,
    TIME,
    WEATHER,
    QUEST,
    DIALOGUE_END,
    CUSTOM,
    ADDON;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<BarkTriggerType> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (BarkTriggerType type : values()) {
            if (type != ADDON && type.serializedName().equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
