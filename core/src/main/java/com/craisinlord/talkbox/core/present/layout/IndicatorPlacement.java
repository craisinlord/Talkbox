package com.craisinlord.talkbox.core.present.layout;

public final class IndicatorPlacement {
    private IndicatorPlacement() {}

    public static float left(float boxRight, float wanted, int cornerWidth, int indicatorSize) {
        return Math.min(wanted, boxRight - cornerWidth - indicatorSize);
    }

    public static float top(float boxBottom, float wanted, int frame, int indicatorSize) {
        return frame <= 0 ? wanted : Math.min(wanted, boxBottom - frame - indicatorSize - 1f);
    }
}
