package com.craisinlord.talkbox.core.api;

import java.util.Locale;
import java.util.Optional;

public enum QuestState {
    NOT_STARTED,
    ACTIVE,
    COMPLETED,
    TURNED_IN,
    FAILED;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<QuestState> byName(String name) {
        for (QuestState state : values()) {
            if (state.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }

    public boolean isFinished() {
        return this == TURNED_IN || this == FAILED;
    }
}
