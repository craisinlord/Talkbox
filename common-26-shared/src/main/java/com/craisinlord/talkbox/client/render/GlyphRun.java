package com.craisinlord.talkbox.client.render;

import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import java.util.Arrays;

public final class GlyphRun implements FormattedCharSequence {
    private int[] codePoints = new int[64];
    private int length;
    private Style style = Style.EMPTY;

    public GlyphRun begin(Style runStyle) {
        length = 0;
        style = runStyle;
        return this;
    }

    public void add(int codePoint) {
        if (length == codePoints.length) {
            codePoints = Arrays.copyOf(codePoints, length * 2);
        }
        codePoints[length++] = codePoint;
    }

    public GlyphRun ofCodePoint(int codePoint, Style runStyle) {
        begin(runStyle).add(codePoint);
        return this;
    }

    public FormattedCharSequence snapshot() {
        return new Frozen(Arrays.copyOf(codePoints, length), style);
    }

    @Override
    public boolean accept(FormattedCharSink sink) {
        for (int i = 0; i < length; i++) {
            if (!sink.accept(i, style, codePoints[i])) {
                return false;
            }
        }
        return true;
    }

    private record Frozen(int[] codePoints, Style style) implements FormattedCharSequence {
        @Override
        public boolean accept(FormattedCharSink sink) {
            for (int i = 0; i < codePoints.length; i++) {
                if (!sink.accept(i, style, codePoints[i])) {
                    return false;
                }
            }
            return true;
        }
    }
}
