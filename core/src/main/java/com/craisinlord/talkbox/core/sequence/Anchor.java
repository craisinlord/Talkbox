package com.craisinlord.talkbox.core.sequence;

import java.util.Objects;
import java.util.Optional;

public record Anchor(Kind kind, String participant, Vec3 offset, String structure, Scale scale) {
    public static final double EYE_HEIGHT = 1.62;

    public enum Kind { WORLD, PLAYER, PARTICIPANT, STRUCTURE, PIECE, SHIP }

    public enum Scale { BLOCKS, SIZE, FOOTPRINT }

    public Anchor {
        Objects.requireNonNull(kind, "kind");
        offset = offset == null ? Vec3.ZERO : offset;
        if (kind == Kind.PARTICIPANT) {
            Objects.requireNonNull(participant, "participant");
        } else {
            participant = null;
        }
        boolean framed = kind == Kind.STRUCTURE || kind == Kind.PIECE;
        if (!framed && kind != Kind.SHIP) {
            structure = null;
        }
        scale = framed && scale != null ? scale : Scale.BLOCKS;
    }

    public Anchor(Kind kind, String participant, Vec3 offset) {
        this(kind, participant, offset, null, Scale.BLOCKS);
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

    public static Anchor structure(String structure, Vec3 offset, Scale scale) {
        return new Anchor(Kind.STRUCTURE, null, offset, structure, scale);
    }

    public static Anchor piece(String piece, Vec3 offset, Scale scale) {
        return new Anchor(Kind.PIECE, null, offset, piece, scale);
    }

    public static Anchor ship(String ship, Vec3 offset) {
        return new Anchor(Kind.SHIP, null, offset, Objects.requireNonNull(ship, "ship"), Scale.BLOCKS);
    }

    public Optional<String> shipName() {
        return kind == Kind.SHIP ? Optional.ofNullable(structure) : Optional.empty();
    }

    public Optional<String> participantAlias() {
        return Optional.ofNullable(participant);
    }

    public Optional<String> structureSelector() {
        return kind == Kind.STRUCTURE ? Optional.ofNullable(structure) : Optional.empty();
    }

    public Optional<String> pieceSelector() {
        return kind == Kind.PIECE ? Optional.ofNullable(structure) : Optional.empty();
    }
}
