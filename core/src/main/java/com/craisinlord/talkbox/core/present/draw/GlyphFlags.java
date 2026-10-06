package com.craisinlord.talkbox.core.present.draw;

public final class GlyphFlags {
    public static final int NONE = 0;
    public static final int BOLD = 1;
    public static final int ITALIC = 1 << 1;
    public static final int UNDERLINE = 1 << 2;
    public static final int STRIKETHROUGH = 1 << 3;

    private GlyphFlags() {}

    public static boolean has(int flags, int flag) {
        return (flags & flag) != 0;
    }
}
