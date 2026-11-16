package com.craisinlord.talkbox.core.client.camera;

public record CameraSettings(boolean disableMotion, boolean disableFovChange, float fovPush, int easeMs, boolean keepLevel) {
    public static final float DEFAULT_FOV_PUSH = 0.12f;
    public static final int DEFAULT_EASE_MS = 500;
    public static final CameraSettings DEFAULT = new CameraSettings(false, false, DEFAULT_FOV_PUSH, DEFAULT_EASE_MS);

    public CameraSettings(boolean disableMotion, boolean disableFovChange, float fovPush, int easeMs) {
        this(disableMotion, disableFovChange, fovPush, easeMs, false);
    }

    public CameraSettings {
        fovPush = Float.isNaN(fovPush) ? DEFAULT_FOV_PUSH : Math.max(0f, Math.min(0.5f, fovPush));
        easeMs = Math.max(1, easeMs);
    }
}
