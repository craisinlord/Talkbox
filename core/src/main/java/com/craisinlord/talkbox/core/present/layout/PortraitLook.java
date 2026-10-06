package com.craisinlord.talkbox.core.present.layout;

public final class PortraitLook {
    public static final float FOLLOW = 0.08f;
    public static final float LIMIT = 12f;

    private PortraitLook() {}

    public static float offset(float mouseDistance) {
        return Math.max(-LIMIT, Math.min(LIMIT, mouseDistance * FOLLOW));
    }
}
