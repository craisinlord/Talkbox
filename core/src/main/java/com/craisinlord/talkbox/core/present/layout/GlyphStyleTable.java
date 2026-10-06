package com.craisinlord.talkbox.core.present.layout;

import com.craisinlord.talkbox.core.addon.AddonText;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.text.TextEffect;
import com.craisinlord.talkbox.core.present.draw.GlyphFlags;
import com.craisinlord.talkbox.core.present.effect.EffectRun;
import com.craisinlord.talkbox.core.present.effect.Gradient;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.text.StyledText.Span;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;

final class GlyphStyleTable {
    static final float SMALL_SCALE = 0.75f;
    static final float BIG_SCALE = 1.5f;
    static final float DEFAULT_SHAKE_AMPLITUDE = 1f;
    static final float DEFAULT_WAVE_AMPLITUDE = 2f;
    static final float DEFAULT_SPEED = 1f;
    static final float NO_RAINBOW = -1f;
    static final String AMPLITUDE_ATTRIBUTE = "a";
    static final String SPEED_ATTRIBUTE = "s";
    static final String FONT_NAMESPACE = "minecraft";
    static final String FONT_ATTRIBUTE = "id";

    private static final Comparator<Span> OUTER_FIRST =
            Comparator.comparingInt(Span::start).thenComparing(Comparator.comparingInt(Span::end).reversed());

    final int[] flags;
    final int[] colors;
    final int[] fonts;
    final float[] scales;
    final float[] shake;
    final float[] shakeSpeed;
    final float[] waveAmplitude;
    final float[] waveSpeed;
    final float[] rainbowSpeed;
    final EffectRun[][] effects;

    private GlyphStyleTable(int length, int baseColor) {
        flags = new int[length];
        colors = new int[length];
        fonts = new int[length];
        scales = new float[length];
        shake = new float[length];
        shakeSpeed = new float[length];
        waveAmplitude = new float[length];
        waveSpeed = new float[length];
        rainbowSpeed = new float[length];
        effects = new EffectRun[length][];
        Arrays.fill(colors, baseColor);
        Arrays.fill(scales, 1f);
        Arrays.fill(rainbowSpeed, NO_RAINBOW);
    }

    static GlyphStyleTable resolve(StyledText text, int baseColor, ColorResolver colors, IdTable fontTable,
            boolean inlineFonts) {
        GlyphStyleTable table = new GlyphStyleTable(text.length(), baseColor);
        List<Span> ordered = new ArrayList<>(text.spans());
        ordered.sort(OUTER_FIRST);
        for (Span span : ordered) {
            int start = Math.min(span.start(), text.length());
            int end = Math.min(span.end(), text.length());
            if (start < end) {
                table.apply(span, start, end, colors, fontTable, inlineFonts ? null : text.text());
            }
        }
        return table;
    }

    float scaleAt(int index) {
        if (scales.length == 0) {
            return 1f;
        }
        return scales[Math.max(0, Math.min(index, scales.length - 1))];
    }

    private void apply(Span span, int start, int end, ColorResolver colors, IdTable fontTable, String cleanText) {
        switch (span.tag()) {
            case "b" -> addFlag(start, end, GlyphFlags.BOLD);
            case "i" -> addFlag(start, end, GlyphFlags.ITALIC);
            case "u" -> addFlag(start, end, GlyphFlags.UNDERLINE);
            case "s" -> addFlag(start, end, GlyphFlags.STRIKETHROUGH);
            case "color" -> applyColor(span, start, end, colors);
            case "gradient" -> applyGradient(span, start, end, colors);
            case "rainbow" -> Arrays.fill(rainbowSpeed, start, end, rainbowSpeed(span));
            case "shake" -> applyShake(span, start, end);
            case "wave" -> applyWave(span, start, end);
            case "small" -> multiplyScale(start, end, SMALL_SCALE);
            case "big" -> multiplyScale(start, end, BIG_SCALE);
            case "font" -> applyFont(span, start, end, fontTable, cleanText);
            default -> applyEffect(span, start, end);
        }
    }

    private void applyEffect(Span span, int start, int end) {
        TextEffect effect = AddonText.effect(span.tag(), span.value(), span.attributes()).orElse(null);
        if (effect == null) {
            return;
        }
        EffectRun run = new EffectRun(TbId.parse(span.tag()), effect, start, end - start);
        for (int i = start; i < end; i++) {
            EffectRun[] before = effects[i];
            int length = before == null ? 0 : before.length;
            EffectRun[] after = length == 0 ? new EffectRun[1] : Arrays.copyOf(before, length + 1);
            after[length] = run;
            effects[i] = after;
        }
    }

    private void addFlag(int start, int end, int flag) {
        for (int i = start; i < end; i++) {
            flags[i] |= flag;
        }
    }

    private void applyColor(Span span, int start, int end, ColorResolver resolver) {
        OptionalInt color = resolver.resolve(span.value());
        if (color.isPresent()) {
            Arrays.fill(colors, start, end, color.getAsInt());
            Arrays.fill(rainbowSpeed, start, end, NO_RAINBOW);
        }
    }

    private void applyGradient(Span span, int start, int end, ColorResolver resolver) {
        Gradient gradient = parseGradient(span.value(), resolver);
        if (gradient == null) {
            return;
        }
        int count = end - start;
        for (int i = start; i < end; i++) {
            colors[i] = gradient.colorAcross(i - start, count);
        }
        Arrays.fill(rainbowSpeed, start, end, NO_RAINBOW);
    }

    static Gradient parseGradient(String value, ColorResolver resolver) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String[] parts = value.split(",");
        int[] stops = new int[parts.length];
        int count = 0;
        for (String part : parts) {
            OptionalInt color = resolver.resolve(part);
            if (color.isPresent()) {
                stops[count++] = color.getAsInt();
            }
        }
        return count == 0 ? null : Gradient.of(Arrays.copyOf(stops, count));
    }

    private void applyShake(Span span, int start, int end) {
        Arrays.fill(shake, start, end, amplitude(span, DEFAULT_SHAKE_AMPLITUDE));
        Arrays.fill(shakeSpeed, start, end, speed(span));
    }

    private void applyWave(Span span, int start, int end) {
        Arrays.fill(waveAmplitude, start, end, amplitude(span, DEFAULT_WAVE_AMPLITUDE));
        Arrays.fill(waveSpeed, start, end, speed(span));
    }

    private static float speed(Span span) {
        return positiveNumber(span.attributes().get(SPEED_ATTRIBUTE), DEFAULT_SPEED);
    }

    private static float rainbowSpeed(Span span) {
        String attribute = span.attributes().get(SPEED_ATTRIBUTE);
        return positiveNumber(attribute != null ? attribute : span.value(), DEFAULT_SPEED);
    }

    private void multiplyScale(int start, int end, float factor) {
        for (int i = start; i < end; i++) {
            scales[i] *= factor;
        }
    }

    private void applyFont(Span span, int start, int end, IdTable fontTable, String cleanText) {
        String id = span.value() != null ? span.value() : span.attributes().get(FONT_ATTRIBUTE);
        TbId font = id == null ? null : TbId.tryParse(id.trim(), FONT_NAMESPACE);
        if (font == null) {
            return;
        }
        for (int i = start; i < end; i++) {
            if (cleanText == null || isIconGlyph(cleanText.codePointAt(i))) {
                fonts[i] = fontTable.intern(font);
            }
        }
    }

    private static boolean isIconGlyph(int codePoint) {
        return Character.getType(codePoint) == Character.PRIVATE_USE;
    }

    private static float amplitude(Span span, float fallback) {
        String attribute = span.attributes().get(AMPLITUDE_ATTRIBUTE);
        return positiveNumber(attribute != null ? attribute : span.value(), fallback);
    }

    static float positiveNumber(String text, float fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        try {
            float value = Float.parseFloat(text.trim());
            return Float.isFinite(value) && value >= 0f ? value : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
