package com.craisinlord.talkbox.core.behavior;

public record HomeSpec(PlaceRef.Point point) {
    public static final String SPAWN = "spawn";
    public static final HomeSpec AT_SPAWN = new HomeSpec(null);

    public boolean isSpawn() {
        return point == null;
    }

    @Override
    public String toString() {
        return point == null ? SPAWN : point.toString();
    }
}
