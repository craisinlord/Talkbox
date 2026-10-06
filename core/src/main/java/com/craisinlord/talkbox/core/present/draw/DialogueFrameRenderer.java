package com.craisinlord.talkbox.core.present.draw;

import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.effect.ColorMath;
import com.craisinlord.talkbox.core.present.effect.EffectMath;
import com.craisinlord.talkbox.core.present.effect.EffectRun;
import com.craisinlord.talkbox.core.present.effect.EffectScratch;
import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.layout.TextLayout;

public final class DialogueFrameRenderer {
    public static final int MIN_VISIBLE_ALPHA = 4;
    public static final int ICON_TINT = ColorMath.WHITE;

    private DialogueFrameRenderer() {}

    public static void fill(DrawList out, TextLayout layout, int revealedCount, long timeMs) {
        fill(out, layout, revealedCount, timeMs, RevealTimes.INSTANT, FrameOptions.DEFAULT);
    }

    public static void fill(DrawList out, TextLayout layout, int revealedCount, long timeMs, RevealTimes revealTimes,
            FrameOptions options) {
        out.reset(layout.fonts(), layout.items());
        fillGlyphs(out, layout, revealedCount, timeMs, revealTimes, options);
        fillIcons(out, layout, revealedCount, timeMs, revealTimes, options);
    }

    private static void fillGlyphs(DrawList out, TextLayout layout, int revealedCount, long timeMs,
            RevealTimes revealTimes, FrameOptions options) {
        AccessibilitySettings accessibility = options.accessibility();
        float motion = accessibility.motionAmplitude();
        long colorTime = accessibility.reduceMotion() ? 0L : timeMs;
        int fadeInMs = options.fadeInMs();
        float opacity = options.opacity();
        long seed = options.seed();
        int count = layout.glyphCount();
        for (int g = 0; g < count; g++) {
            int charIndex = layout.glyphCharIndex(g);
            if (charIndex >= revealedCount) {
                break;
            }
            int color = layout.glyphRainbow(g)
                    ? ColorMath.withAlpha(EffectMath.rainbowColor(g, EffectMath.scaledTime(colorTime, layout.glyphRainbowSpeed(g))), ColorMath.alpha(layout.glyphColor(g)))
                    : layout.glyphColor(g);
            EffectRun[] runs = layout.glyphEffects(g);
            EffectScratch effect = null;
            if (runs != null) {
                effect = out.effects();
                effect.begin(layout.glyphCodePoint(g), colorTime, seed, color);
                for (EffectRun run : runs) {
                    run.apply(effect, charIndex);
                }
                color = effect.argb();
            }
            color = accessibility.color(color);
            float alpha = opacity * EffectMath.revealAlpha(timeMs, revealTimes.revealTimeMs(charIndex), fadeInMs);
            if (effect != null) {
                alpha *= effect.opacityFactor(accessibility.reduceMotion());
            }
            color = ColorMath.multiplyAlpha(color, alpha);
            if (ColorMath.alpha(color) < MIN_VISIBLE_ALPHA) {
                continue;
            }
            float scale = layout.glyphScale(g);
            float x = layout.glyphX(g);
            float y = layout.glyphY(g);
            float advance = layout.glyphAdvance(g);
            float height = layout.glyphHeight(g);
            if (effect != null) {
                float factor = effect.scaleFactor(motion);
                x += effect.offsetX(motion) * scale + advance * (1f - factor) * 0.5f;
                y += effect.offsetY(motion) * scale + height * (1f - factor) * 0.5f;
                scale *= factor;
                advance *= factor;
                height *= factor;
            }
            if (motion > 0f) {
                float shake = layout.glyphShakeAmplitude(g) * motion * scale;
                if (shake > 0f) {
                    long shakeTime = EffectMath.scaledTime(timeMs, layout.glyphShakeSpeed(g));
                    x += EffectMath.shakeX(seed, g, shakeTime) * shake;
                    y += EffectMath.shakeY(seed, g, shakeTime) * shake;
                }
                float wave = layout.glyphWaveAmplitude(g) * motion * scale;
                if (wave > 0f) {
                    y -= EffectMath.wave(g, timeMs, layout.glyphWaveSpeed(g)) * wave;
                }
            }
            int flags = layout.glyphFlags(g);
            if (!layout.glyphWhitespace(g)) {
                out.addGlyph(layout.glyphCodePoint(g), x, y, advance, color, scale, layout.glyphFont(g), flags);
            }
            if (layout.glyphHasDecoration(g)) {
                addDecorations(out, flags, x, y, advance, height, scale, color);
            }
        }
    }

    private static void addDecorations(DrawList out, int flags, float x, float y, float advance, float height,
            float scale, int color) {
        float right = x + advance;
        if (GlyphFlags.has(flags, GlyphFlags.UNDERLINE)) {
            float bottom = y + height;
            out.addQuad(x, bottom - scale, right, bottom, color);
        }
        if (GlyphFlags.has(flags, GlyphFlags.STRIKETHROUGH)) {
            float middle = y + height * 0.5f;
            out.addQuad(x, middle - scale, right, middle, color);
        }
    }

    private static void fillIcons(DrawList out, TextLayout layout, int revealedCount, long timeMs,
            RevealTimes revealTimes, FrameOptions options) {
        int lastChar = layout.textLength() - 1;
        int count = layout.iconCount();
        for (int i = 0; i < count; i++) {
            int anchor = Math.min(layout.iconCharIndex(i), lastChar);
            if (anchor >= revealedCount) {
                break;
            }
            long revealTime = anchor < 0 ? RevealTimes.ALREADY_REVEALED : revealTimes.revealTimeMs(anchor);
            float alpha = options.opacity() * EffectMath.revealAlpha(timeMs, revealTime, options.fadeInMs());
            int color = ColorMath.multiplyAlpha(ICON_TINT, alpha);
            if (ColorMath.alpha(color) >= MIN_VISIBLE_ALPHA) {
                out.addIcon(layout.iconItem(i), layout.iconX(i), layout.iconY(i), layout.iconSize(i), color);
            }
        }
    }
}
