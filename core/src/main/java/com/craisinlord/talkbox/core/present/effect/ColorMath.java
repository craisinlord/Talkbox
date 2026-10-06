package com.craisinlord.talkbox.core.present.effect;

public final class ColorMath {
    public static final int WHITE = 0xFFFFFFFF;
    public static final float HIGH_CONTRAST_MIN_LUMINANCE = 0.65f;
    private static final float ROUNDING_MARGIN = 0.004f;

    private ColorMath() {}

    public static int alpha(int argb) {
        return argb >>> 24;
    }

    public static int red(int argb) {
        return (argb >> 16) & 0xFF;
    }

    public static int green(int argb) {
        return (argb >> 8) & 0xFF;
    }

    public static int blue(int argb) {
        return argb & 0xFF;
    }

    public static int argb(int alpha, int red, int green, int blue) {
        return (clampChannel(alpha) << 24) | (clampChannel(red) << 16) | (clampChannel(green) << 8) | clampChannel(blue);
    }

    public static int withAlpha(int argb, int alpha) {
        return (clampChannel(alpha) << 24) | (argb & 0x00FFFFFF);
    }

    public static int multiplyAlpha(int argb, float factor) {
        if (factor >= 1f) {
            return argb;
        }
        if (factor <= 0f) {
            return argb & 0x00FFFFFF;
        }
        return withAlpha(argb, Math.round(alpha(argb) * factor));
    }

    public static int lerp(int from, int to, float t) {
        if (t <= 0f) {
            return from;
        }
        if (t >= 1f) {
            return to;
        }
        return argb(
                lerpChannel(alpha(from), alpha(to), t),
                lerpChannel(red(from), red(to), t),
                lerpChannel(green(from), green(to), t),
                lerpChannel(blue(from), blue(to), t));
    }

    public static int hsv(float hue, float saturation, float value) {
        float h = (hue - (float) Math.floor(hue)) * 6f;
        int sector = (int) h;
        float fraction = h - sector;
        float p = value * (1f - saturation);
        float q = value * (1f - saturation * fraction);
        float t = value * (1f - saturation * (1f - fraction));
        float r;
        float g;
        float b;
        switch (sector) {
            case 0: r = value; g = t; b = p; break;
            case 1: r = q; g = value; b = p; break;
            case 2: r = p; g = value; b = t; break;
            case 3: r = p; g = q; b = value; break;
            case 4: r = t; g = p; b = value; break;
            default: r = value; g = p; b = q; break;
        }
        return argb(255, Math.round(r * 255f), Math.round(g * 255f), Math.round(b * 255f));
    }

    public static float luminance(int argb) {
        return (0.2126f * red(argb) + 0.7152f * green(argb) + 0.0722f * blue(argb)) / 255f;
    }

    public static int highContrast(int argb) {
        int opaque = argb | 0xFF000000;
        float luminance = luminance(opaque);
        if (luminance >= HIGH_CONTRAST_MIN_LUMINANCE) {
            return opaque;
        }
        float mix = (HIGH_CONTRAST_MIN_LUMINANCE - luminance) / (1f - luminance);
        return lerp(opaque, WHITE, mix + ROUNDING_MARGIN);
    }

    private static int lerpChannel(int from, int to, float t) {
        return Math.round(from + (to - from) * t);
    }

    private static int clampChannel(int value) {
        return value < 0 ? 0 : Math.min(value, 255);
    }
}
