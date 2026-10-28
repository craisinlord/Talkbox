package com.craisinlord.talkbox.core.quest.def;

import java.util.Locale;
import java.util.Optional;

public enum QuestClock {
    GAME,
    REAL;

    public static final long MILLIS_PER_TICK = 50L;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<QuestClock> byName(String name) {
        for (QuestClock clock : values()) {
            if (clock.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                return Optional.of(clock);
            }
        }
        return Optional.empty();
    }
}
