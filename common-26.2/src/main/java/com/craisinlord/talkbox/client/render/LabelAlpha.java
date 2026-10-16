package com.craisinlord.talkbox.client.render;

public final class LabelAlpha {
    private static final float SEE_THROUGH = 32f / 255f;

    private LabelAlpha() {}

    public static float seeThrough(float backgroundOpacity) {
        return SEE_THROUGH;
    }
}
