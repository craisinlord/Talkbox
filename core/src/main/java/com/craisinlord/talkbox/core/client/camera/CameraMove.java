package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.sequence.Easing;

public record CameraMove(Integer durationMs, Easing easing) {
    public static final CameraMove DEFAULT = new CameraMove(null, null);

    public CameraMove {
        durationMs = durationMs == null ? null : Integer.valueOf(Math.max(0, durationMs));
    }

    public CameraMove over(CameraMove base) {
        return new CameraMove(durationMs == null ? base.durationMs : durationMs, easing == null ? base.easing : easing);
    }

    public float progress(long elapsedMs, int fallbackMs) {
        int duration = durationOr(fallbackMs);
        float t = duration <= 0 ? 1f : Math.max(0f, Math.min(1f, elapsedMs / (float) duration));
        return easing == null ? CameraMath.smoothstep(t) : (float) easing.apply(t);
    }

    public boolean finished(long elapsedMs, int fallbackMs) {
        return elapsedMs >= durationOr(fallbackMs);
    }

    private int durationOr(int fallbackMs) {
        return durationMs == null ? fallbackMs : durationMs;
    }
}
