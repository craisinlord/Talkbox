package com.craisinlord.talkbox.core.client.camera;

public record CameraLens(float normalFov, float shownFov) {
    public static CameraLens plain(float fov) {
        return new CameraLens(fov, fov);
    }

    public static double zoomed(double fov, double zoom) {
        if (zoom == 1.0) {
            return fov;
        }
        double half = Math.atan(Math.tan(Math.toRadians(fov) / 2.0) / zoom);
        return Math.max(CameraPresets.MIN_FOV, Math.min(CameraPresets.MAX_FOV, Math.toDegrees(half) * 2.0));
    }
}
