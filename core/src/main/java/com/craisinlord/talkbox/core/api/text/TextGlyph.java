package com.craisinlord.talkbox.core.api.text;

public interface TextGlyph {
    int index();

    int count();

    int codePoint();

    long timeMs();

    long seed();
}
