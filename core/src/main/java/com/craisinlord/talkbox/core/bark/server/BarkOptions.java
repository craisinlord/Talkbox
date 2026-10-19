package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.bark.net.BarkWireLimits;

public record BarkOptions(
        boolean enabled,
        int minNpcIntervalTicks,
        int minPlayerIntervalTicks,
        int minDisplayTicks,
        int maxDisplayTicks,
        int autoBaseTicks,
        double autoTicksPerChar) {
    public static final BarkOptions DEFAULT = new BarkOptions(true, 60, 40, 40, 200, 30, 1.4);

    public BarkOptions {
        minNpcIntervalTicks = Math.max(0, minNpcIntervalTicks);
        minPlayerIntervalTicks = Math.max(0, minPlayerIntervalTicks);
        minDisplayTicks = Math.max(1, Math.min(BarkWireLimits.MAX_DISPLAY_TICKS, minDisplayTicks));
        maxDisplayTicks = Math.max(minDisplayTicks, Math.min(BarkWireLimits.MAX_DISPLAY_TICKS, maxDisplayTicks));
        autoBaseTicks = Math.max(0, autoBaseTicks);
        autoTicksPerChar = Double.isNaN(autoTicksPerChar) ? 0 : Math.max(0, autoTicksPerChar);
    }

    public int autoDuration(int plainChars) {
        long ticks = Math.round(autoBaseTicks + Math.max(0, plainChars) * autoTicksPerChar);
        return (int) Math.max(minDisplayTicks, Math.min(maxDisplayTicks, ticks));
    }

    public BarkOptions withEnabled(boolean value) {
        return new BarkOptions(value, minNpcIntervalTicks, minPlayerIntervalTicks, minDisplayTicks, maxDisplayTicks, autoBaseTicks, autoTicksPerChar);
    }

    public BarkOptions withIntervals(int npcTicks, int playerTicks) {
        return new BarkOptions(enabled, npcTicks, playerTicks, minDisplayTicks, maxDisplayTicks, autoBaseTicks, autoTicksPerChar);
    }
}
