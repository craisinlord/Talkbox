package com.craisinlord.talkbox.core.present.effect;

public final class EffectMath {
    public static final int SHAKE_STEP_MS = 50;
    public static final double WAVE_RADIANS_PER_MS = Math.PI * 2.0 / 1000.0;
    public static final double WAVE_PHASE_PER_GLYPH = 0.55;
    public static final int RAINBOW_CYCLE_MS = 2000;
    public static final float RAINBOW_HUE_PER_GLYPH = 0.06f;
    public static final float RAINBOW_SATURATION = 0.7f;
    public static final float RAINBOW_VALUE = 1.0f;

    private static final float UNIT_FROM_24_BITS = 1f / (1 << 24);

    private EffectMath() {}

    public static long scaledTime(long timeMs, float speed) {
        return speed == 1f ? timeMs : Math.round(timeMs * (double) speed);
    }

    public static long shakeStep(long timeMs) {
        return Math.floorDiv(timeMs, SHAKE_STEP_MS);
    }

    public static float shakeX(long seed, int glyphIndex, long timeMs) {
        return jitter(seed, glyphIndex * 2L, shakeStep(timeMs));
    }

    public static float shakeY(long seed, int glyphIndex, long timeMs) {
        return jitter(seed, glyphIndex * 2L + 1L, shakeStep(timeMs));
    }

    public static float jitter(long seed, long channel, long step) {
        long hash = mix(seed ^ mix(channel * 0x9E3779B97F4A7C15L + step * 0xC2B2AE3D27D4EB4FL));
        return (hash >>> 40) * UNIT_FROM_24_BITS * 2f - 1f;
    }

    public static float wave(int glyphIndex, long timeMs, float speed) {
        return (float) Math.sin(timeMs * WAVE_RADIANS_PER_MS * speed - glyphIndex * WAVE_PHASE_PER_GLYPH);
    }

    public static float rainbowHue(int glyphIndex, long timeMs) {
        float hue = glyphIndex * RAINBOW_HUE_PER_GLYPH + Math.floorMod(timeMs, RAINBOW_CYCLE_MS) / (float) RAINBOW_CYCLE_MS;
        return hue - (float) Math.floor(hue);
    }

    public static int rainbowColor(int glyphIndex, long timeMs) {
        return ColorMath.hsv(rainbowHue(glyphIndex, timeMs), RAINBOW_SATURATION, RAINBOW_VALUE);
    }

    public static float revealAlpha(long timeMs, long revealTimeMs, int fadeInMs) {
        if (fadeInMs <= 0 || revealTimeMs <= timeMs - fadeInMs) {
            return 1f;
        }
        if (revealTimeMs >= timeMs) {
            return 0f;
        }
        return (timeMs - revealTimeMs) / (float) fadeInMs;
    }

    private static long mix(long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
