package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.present.draw.DialogueFrameRenderer;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.draw.FrameOptions;
import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.present.layout.TextLayouter;
import com.craisinlord.talkbox.core.style.ColorResolver;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public final class MarkupText {
    public static final String PLAYER_TAG = "player";

    private final GlyphMetrics metrics;
    private final Supplier<String> playerName;
    private final BooleanSupplier cleanFont;
    private final Supplier<FrameOptions> frameOptions;
    private String source;
    private float width = -1f;
    private float scale = -1f;
    private int color;
    private LayoutOptions.Alignment alignment;
    private ColorResolver colors;
    private TbId font;
    private boolean inlineFonts;
    private TextLayout layout;

    public MarkupText(GlyphMetrics metrics, Supplier<String> playerName, BooleanSupplier cleanFont, Supplier<FrameOptions> frameOptions) {
        this.metrics = metrics;
        this.playerName = playerName;
        this.cleanFont = cleanFont;
        this.frameOptions = frameOptions;
    }

    public TextLayout layout(String markup, float maxWidth, float textScale, int baseColor, LayoutOptions.Alignment align,
            ColorResolver resolver) {
        return layout(markup, maxWidth, textScale, baseColor, align, resolver, null);
    }

    public TextLayout layout(String markup, float maxWidth, float textScale, int baseColor, LayoutOptions.Alignment align,
            ColorResolver resolver, TbId fontId) {
        String text = markup == null ? "" : markup;
        TbId resolvedFont = fontId == null ? LayoutOptions.MINECRAFT_DEFAULT_FONT : fontId;
        boolean inline = !cleanFont.getAsBoolean();
        if (layout != null && inline == inlineFonts && text.equals(source) && maxWidth == width && textScale == scale && baseColor == color
                && align == alignment && Objects.equals(resolver, colors) && resolvedFont.equals(font)) {
            return layout;
        }
        source = text;
        width = maxWidth;
        scale = textScale;
        color = baseColor;
        alignment = align;
        colors = resolver;
        font = resolvedFont;
        inlineFonts = inline;
        LayoutOptions options = LayoutOptions.of(maxWidth, baseColor).withAlignment(align).withTextScale(textScale)
                .withDefaultFont(resolvedFont).withInlineFonts(inline);
        layout = TextLayouter.layout(MarkupParser.lenient().parse(text, event -> PLAYER_TAG.equals(event.tag()) ? playerName.get() : null)
                .text(), options, resolver == null ? ColorResolver.DEFAULT : resolver, metrics);
        return layout;
    }

    public void fill(DrawList out, long timeMs) {
        if (layout == null) {
            out.clear();
            return;
        }
        DialogueFrameRenderer.fill(out, layout, layout.textLength(), timeMs, RevealTimes.INSTANT, frameOptions.get());
    }

    public float width() {
        return layout == null ? 0f : layout.width();
    }

    public float height() {
        return layout == null ? 0f : layout.height();
    }
}
