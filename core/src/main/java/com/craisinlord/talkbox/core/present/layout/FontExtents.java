package com.craisinlord.talkbox.core.present.layout;

public record FontExtents(float above, float below) {
    public static final FontExtents NONE = new FontExtents(0f, 0f);

    public FontExtents {
        above = Math.max(0f, above);
        below = Math.max(0f, below);
    }

    public FontExtents max(FontExtents other) {
        return new FontExtents(Math.max(above, other.above), Math.max(below, other.below));
    }
}
