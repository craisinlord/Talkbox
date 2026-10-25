package com.craisinlord.talkbox.core.relationship;

import java.util.Locale;
import java.util.Optional;

public enum Notify {
    NONE("none"),
    TIER("tier"),
    ALWAYS("always");

    private final String id;

    Notify(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public boolean toastFor(boolean tierChanged) {
        return this == ALWAYS || this == TIER && tierChanged;
    }

    public static Optional<Notify> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (Notify notify : values()) {
            if (notify.id.equals(normalized)) {
                return Optional.of(notify);
            }
        }
        return Optional.empty();
    }
}
