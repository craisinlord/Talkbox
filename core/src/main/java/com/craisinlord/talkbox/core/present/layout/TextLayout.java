package com.craisinlord.talkbox.core.present.layout;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.present.draw.GlyphFlags;
import com.craisinlord.talkbox.core.present.effect.EffectRun;
import java.util.List;

public final class TextLayout {
    private final int textLength;
    private final List<TbId> fonts;
    private final List<TbId> items;
    private final GlyphColumns glyphs;
    private final IconColumns icons;
    private final int lineCount;
    private final float width;
    private final float height;

    TextLayout(int textLength, List<TbId> fonts, List<TbId> items, GlyphColumns glyphs, IconColumns icons,
            int lineCount, float width, float height) {
        this.textLength = textLength;
        this.fonts = fonts;
        this.items = items;
        this.glyphs = glyphs;
        this.icons = icons;
        this.lineCount = lineCount;
        this.width = width;
        this.height = height;
    }

    public int textLength() {
        return textLength;
    }

    public List<TbId> fonts() {
        return fonts;
    }

    public List<TbId> items() {
        return items;
    }

    public int lineCount() {
        return lineCount;
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    public int glyphCount() {
        return glyphs.count;
    }

    public int glyphCodePoint(int index) {
        return glyphs.codePoints[index];
    }

    public int glyphCharIndex(int index) {
        return glyphs.charIndices[index];
    }

    public float glyphX(int index) {
        return glyphs.x[index];
    }

    public float glyphY(int index) {
        return glyphs.y[index];
    }

    public float glyphAdvance(int index) {
        return glyphs.advances[index];
    }

    public float glyphHeight(int index) {
        return glyphs.heights[index];
    }

    public float glyphScale(int index) {
        return glyphs.scales[index];
    }

    public int glyphColor(int index) {
        return glyphs.colors[index];
    }

    public int glyphFont(int index) {
        return glyphs.fonts[index];
    }

    public int glyphFlags(int index) {
        return glyphs.flags[index];
    }

    public float glyphShakeAmplitude(int index) {
        return glyphs.shake[index];
    }

    public float glyphShakeSpeed(int index) {
        return glyphs.shakeSpeed[index];
    }

    public float glyphWaveAmplitude(int index) {
        return glyphs.waveAmplitude[index];
    }

    public float glyphWaveSpeed(int index) {
        return glyphs.waveSpeed[index];
    }

    public boolean glyphRainbow(int index) {
        return glyphs.rainbowSpeed[index] != GlyphStyleTable.NO_RAINBOW;
    }

    public float glyphRainbowSpeed(int index) {
        return glyphs.rainbowSpeed[index];
    }

    public EffectRun[] glyphEffects(int index) {
        return glyphs.effects[index];
    }

    public boolean glyphWhitespace(int index) {
        return glyphs.whitespace[index];
    }

    public boolean glyphHasDecoration(int index) {
        return (glyphs.flags[index] & (GlyphFlags.UNDERLINE | GlyphFlags.STRIKETHROUGH)) != 0;
    }

    public int iconCount() {
        return icons.count;
    }

    public int iconItem(int index) {
        return icons.items[index];
    }

    public int iconCharIndex(int index) {
        return icons.charIndices[index];
    }

    public float iconX(int index) {
        return icons.x[index];
    }

    public float iconY(int index) {
        return icons.y[index];
    }

    public float iconSize(int index) {
        return icons.sizes[index];
    }
}
