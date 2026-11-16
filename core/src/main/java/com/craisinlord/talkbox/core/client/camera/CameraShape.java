package com.craisinlord.talkbox.core.client.camera;

public enum CameraShape {
    EYES(false),
    FACE(false),
    EXTREME_CLOSE(false),
    PLAYER_FACE(true),
    OVER_SHOULDER(true),
    REVERSE(true),
    TWO_SHOT(true),
    WIDE(true),
    LOW_ANGLE(true),
    HIGH_ANGLE(true),
    FREE(true);

    private final boolean sides;

    CameraShape(boolean sides) {
        this.sides = sides;
    }

    public boolean moves() {
        return this != EYES;
    }

    public boolean hasSides() {
        return sides;
    }
}
