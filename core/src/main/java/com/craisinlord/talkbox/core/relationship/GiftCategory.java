package com.craisinlord.talkbox.core.relationship;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public enum GiftCategory {
    LOVED("loved"),
    LIKED("liked"),
    NEUTRAL("neutral"),
    DISLIKED("disliked"),
    HATED("hated"),
    REFUSED("refused");

    public static final List<GiftCategory> PRECEDENCE = List.of(REFUSED, LOVED, HATED, LIKED, DISLIKED);
    public static final List<GiftCategory> VALUED = List.of(LOVED, LIKED, NEUTRAL, DISLIKED, HATED);

    private final String id;

    GiftCategory(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static Optional<GiftCategory> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (GiftCategory category : values()) {
            if (category.id.equals(normalized)) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }
}
