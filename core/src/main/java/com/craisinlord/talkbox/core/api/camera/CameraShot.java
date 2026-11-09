package com.craisinlord.talkbox.core.api.camera;

public record CameraShot(double eyeX, double eyeY, double eyeZ, double targetX, double targetY, double targetZ, float fov, long elapsedMs) {
    public float yawToTarget() {
        return (float) (Math.toDegrees(Math.atan2(targetZ - eyeZ, targetX - eyeX)) - 90.0);
    }

    public float pitchToTarget() {
        return (float) -Math.toDegrees(Math.atan2(targetY - eyeY, Math.hypot(targetX - eyeX, targetZ - eyeZ)));
    }

    public double distance() {
        double x = targetX - eyeX;
        double y = targetY - eyeY;
        double z = targetZ - eyeZ;
        return Math.sqrt(x * x + y * y + z * z);
    }
}
