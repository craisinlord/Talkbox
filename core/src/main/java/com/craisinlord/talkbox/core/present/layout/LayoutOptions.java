package com.craisinlord.talkbox.core.present.layout;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record LayoutOptions(
        float maxWidth,
        Alignment alignment,
        int baseColor,
        TbId defaultFont,
        float lineSpacing,
        float textScale,
        boolean inlineFonts) {
    public static final TbId MINECRAFT_DEFAULT_FONT = TbId.of("minecraft", "default");
    public static final float UNLIMITED_WIDTH = 0f;

    public enum Alignment { LEFT, CENTER }

    public LayoutOptions {
        Objects.requireNonNull(alignment, "alignment");
        Objects.requireNonNull(defaultFont, "defaultFont");
        if (Float.isNaN(maxWidth) || maxWidth < 0) {
            throw new IllegalArgumentException("maxWidth must be zero (unlimited) or positive");
        }
        if (!(textScale > 0)) {
            throw new IllegalArgumentException("textScale must be positive");
        }
        lineSpacing = Math.max(0f, lineSpacing);
    }

    public LayoutOptions(float maxWidth, Alignment alignment, int baseColor, TbId defaultFont, float lineSpacing, float textScale) {
        this(maxWidth, alignment, baseColor, defaultFont, lineSpacing, textScale, true);
    }

    public static LayoutOptions of(float maxWidth, int baseColor) {
        return new LayoutOptions(maxWidth, Alignment.LEFT, baseColor, MINECRAFT_DEFAULT_FONT, 0f, 1f);
    }

    public boolean wraps() {
        return maxWidth > 0;
    }

    public LayoutOptions withAlignment(Alignment value) {
        return new LayoutOptions(maxWidth, value, baseColor, defaultFont, lineSpacing, textScale, inlineFonts);
    }

    public LayoutOptions withDefaultFont(TbId value) {
        return new LayoutOptions(maxWidth, alignment, baseColor, value, lineSpacing, textScale, inlineFonts);
    }

    public LayoutOptions withLineSpacing(float value) {
        return new LayoutOptions(maxWidth, alignment, baseColor, defaultFont, value, textScale, inlineFonts);
    }

    public LayoutOptions withTextScale(float value) {
        return new LayoutOptions(maxWidth, alignment, baseColor, defaultFont, lineSpacing, value, inlineFonts);
    }

    public LayoutOptions withInlineFonts(boolean value) {
        return new LayoutOptions(maxWidth, alignment, baseColor, defaultFont, lineSpacing, textScale, value);
    }
}
