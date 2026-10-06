package com.craisinlord.talkbox.core.present.effect;

import com.craisinlord.talkbox.core.api.text.GlyphStyle;
import com.craisinlord.talkbox.core.api.text.TextGlyph;

public final class EffectScratch implements TextGlyph, GlyphStyle {
    public static final float MAX_OFFSET = 64f;
    public static final float MIN_SCALE = 0.1f;
    public static final float MAX_SCALE = 4f;
    private static final int RGB = 0x00FFFFFF;

    private int codePoint;
    private long timeMs;
    private long seed;
    private int startColor;
    private int index;
    private int count;
    private int color;
    private float x;
    private float y;
    private float scale;
    private float opacity;

    public void begin(int glyphCodePoint, long time, long lineSeed, int argb) {
        codePoint = glyphCodePoint;
        timeMs = time;
        seed = lineSeed;
        startColor = argb;
        reset();
    }

    void at(int glyphIndex, int glyphCount) {
        index = glyphIndex;
        count = glyphCount;
    }

    void reset() {
        color = startColor;
        x = 0f;
        y = 0f;
        scale = 1f;
        opacity = 1f;
    }

    public int argb() {
        return color;
    }

    public float offsetX(float motion) {
        return clampOffset(x) * motion;
    }

    public float offsetY(float motion) {
        return clampOffset(y) * motion;
    }

    public float scaleFactor(float motion) {
        float safe = Float.isFinite(scale) ? Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale)) : 1f;
        return 1f + (safe - 1f) * Math.min(1f, motion);
    }

    public float opacityFactor(boolean reduceMotion) {
        return reduceMotion || Float.isNaN(opacity) ? 1f : Math.max(0f, Math.min(1f, opacity));
    }

    private static float clampOffset(float value) {
        return Float.isFinite(value) ? Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, value)) : 0f;
    }

    @Override
    public int index() {
        return index;
    }

    @Override
    public int count() {
        return count;
    }

    @Override
    public int codePoint() {
        return codePoint;
    }

    @Override
    public long timeMs() {
        return timeMs;
    }

    @Override
    public long seed() {
        return seed;
    }

    @Override
    public int color() {
        return color & RGB;
    }

    @Override
    public void color(int rgb) {
        color = color & ~RGB | rgb & RGB;
    }

    @Override
    public void move(float moveX, float moveY) {
        x += moveX;
        y += moveY;
    }

    @Override
    public void scale(float factor) {
        scale *= factor;
    }

    @Override
    public void opacity(float factor) {
        opacity *= factor;
    }
}
