package com.craisinlord.talkbox.core.api.text;

@FunctionalInterface
public interface TextEffect {
    void apply(TextGlyph glyph, GlyphStyle style);
}
