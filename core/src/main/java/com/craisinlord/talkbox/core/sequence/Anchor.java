package com.craisinlord.talkbox.core.sequence;

import java.util.Objects;
import java.util.Optional;

public record Anchor(Kind kind, String participant, Vec3 offset) {
    public static final double EYE_HEIGHT = 1.62;

    public enum Kind { WORLD, PLAYER, PARTICIPANT }

    public Anchor {
        Objects.requireNonNull(kind, "kind");
        offset = offset == null ? Vec3.ZERO : offset;
        if (kind == Kind.PARTICIPANT) {
            Objects.requireNonNull(participant, "participant");
        } else {
            participant = null;
        }
    }

    public static Anchor world(Vec3 position) {
        return new Anchor(Kind.WORLD, null, position);
    }

    public static Anchor player(Vec3 offset) {
        return new Anchor(Kind.PLAYER, null, offset);
    }

    public static Anchor participant(String alias, Vec3 offset) {
        return new Anchor(Kind.PARTICIPANT, alias, offset);
    }

    public Optional<String> participantAlias() {
        return Optional.ofNullable(participant);
    }
}
