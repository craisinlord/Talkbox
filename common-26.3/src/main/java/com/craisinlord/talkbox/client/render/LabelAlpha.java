package com.craisinlord.talkbox.client.render;

public final class LabelAlpha {
    private static final float MINIMUM = 0.5f;
    private static final float BASE = 0.75f;

    private LabelAlpha() {}

    // same as vanilla 26.3, the flat 32/255 from 26.1/26.2 made name plates look all grey here
    public static float seeThrough(float backgroundOpacity) {
        return Math.min(1f, Math.max((backgroundOpacity + BASE) * 0.5f, MINIMUM));
    }
}
