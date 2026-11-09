package com.craisinlord.talkbox.core.api.integration;

import java.util.Locale;
import java.util.Optional;

public enum ExternalQuestState {
    UNKNOWN,
    LOCKED,
    AVAILABLE,
    ACTIVE,
    COMPLETED,
    FAILED;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<ExternalQuestState> byKey(String key) {
        if (key == null) {
            return Optional.empty();
        }
        String normalized = key.trim().toLowerCase(Locale.ROOT);
        for (ExternalQuestState state : values()) {
            if (state.key().equals(normalized)) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }
}
