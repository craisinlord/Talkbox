package com.craisinlord.talkbox.core.state;

import java.util.Locale;
import java.util.Optional;

public enum VariableScope {
    PLAYER("player"),
    NPC("npc"),
    TEAM("team"),
    VILLAGE("village"),
    GLOBAL("global"),
    SESSION("session");

    private final String prefix;

    VariableScope(String prefix) {
        this.prefix = prefix;
    }

    public String prefix() {
        return prefix;
    }

    public static Optional<VariableScope> byPrefix(String prefix) {
        String key = prefix.toLowerCase(Locale.ROOT);
        for (VariableScope scope : values()) {
            if (scope.prefix.equals(key)) {
                return Optional.of(scope);
            }
        }
        return Optional.empty();
    }
}
