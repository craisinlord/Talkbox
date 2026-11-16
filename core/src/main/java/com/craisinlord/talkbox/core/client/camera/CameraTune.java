package com.craisinlord.talkbox.core.client.camera;

public record CameraTune(CameraSide side, double zoom, double distance, double height, float roll) {
    public static final double MIN_ZOOM = 0.5;
    public static final double MAX_ZOOM = 4.0;
    public static final double MIN_DISTANCE = 0.25;
    public static final double MAX_DISTANCE = 4.0;
    public static final double MAX_HEIGHT = 4.0;
    public static final float MAX_ROLL = 45f;
    public static final CameraTune NONE = new CameraTune(null, 1.0, 1.0, 0.0, 0f);

    public CameraTune {
        zoom = clamp(zoom, MIN_ZOOM, MAX_ZOOM, 1.0);
        distance = clamp(distance, MIN_DISTANCE, MAX_DISTANCE, 1.0);
        height = clamp(height, -MAX_HEIGHT, MAX_HEIGHT, 0.0);
        roll = (float) clamp(roll, -MAX_ROLL, MAX_ROLL, 0.0);
    }

    public CameraTune over(CameraTune base) {
        return new CameraTune(side == null ? base.side : side, zoom * base.zoom, distance * base.distance, height + base.height, roll + base.roll);
    }

    public CameraTune level() {
        return roll == 0f ? this : new CameraTune(side, zoom, distance, height, 0f);
    }

    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
    }
}
