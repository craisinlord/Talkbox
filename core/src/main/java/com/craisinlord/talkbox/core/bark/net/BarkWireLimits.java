package com.craisinlord.talkbox.core.bark.net;

public final class BarkWireLimits {
    public static final int MAX_HANDLE_CHARS = 256;
    public static final int MAX_MARKUP_CHARS = 1_024;
    public static final int MAX_TRANSLATE_KEY_CHARS = 256;
    public static final int MAX_MOOD_CHARS = 64;
    public static final int MAX_BARK_REF_CHARS = 512;
    public static final int MAX_DISPLAY_TICKS = 20 * 60;
    public static final int MAX_STYLE_FLAGS = 0xFFFF;

    private BarkWireLimits() {}
}
