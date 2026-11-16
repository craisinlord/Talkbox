package com.craisinlord.talkbox.core.client.camera;

public final class CameraMath {
    public static final float THIRDS_FRACTION = 1f / 3f;
    public static final float MAX_PITCH = 90f;

    private CameraMath() {}

    public static float smoothstep(float t) {
        float x = t < 0f ? 0f : Math.min(t, 1f);
        return x * x * (3f - 2f * x);
    }

    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360f;
        if (wrapped >= 180f) {
            wrapped -= 360f;
        }
        if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }

    public static float lerpAngle(float from, float to, float t) {
        return from + wrapDegrees(to - from) * t;
    }

    public static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    public static float yawTowards(double dx, double dz) {
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
    }

    public static float pitchTowards(double dx, double dy, double dz) {
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        return (float) -Math.toDegrees(Math.atan2(dy, horizontal));
    }

    public static float thirdsPitchOffset(float verticalFovDegrees) {
        double half = Math.toRadians(verticalFovDegrees) / 2.0;
        return (float) Math.toDegrees(Math.atan(Math.tan(half) * THIRDS_FRACTION));
    }

    public static float clampPitch(float pitch) {
        return Math.max(-MAX_PITCH, Math.min(MAX_PITCH, pitch));
    }
}
