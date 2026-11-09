package com.craisinlord.talkbox.core.api.text;

public interface GlyphStyle {
    int color();

    void color(int rgb);

    void move(float x, float y);

    void scale(float factor);

    void opacity(float factor);
}
