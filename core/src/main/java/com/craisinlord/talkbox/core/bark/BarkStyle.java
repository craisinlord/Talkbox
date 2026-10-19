package com.craisinlord.talkbox.core.bark;

import java.util.Locale;
import java.util.Map;

public final class BarkStyle {
    public static final int NONE = 0;
    public static final int INSTANT = 1;
    public static final int SHOUT = 1 << 1;
    public static final int WHISPER = 1 << 2;
    public static final int NO_VOICE = 1 << 3;
    public static final Map<String, Integer> NAMES = Map.of(
            "instant", INSTANT,
            "shout", SHOUT,
            "whisper", WHISPER,
            "no_voice", NO_VOICE);

    private BarkStyle() {}

    public static int byName(String name) {
        Integer flag = name == null ? null : NAMES.get(name.trim().toLowerCase(Locale.ROOT));
        return flag == null ? -1 : flag;
    }

    public static boolean has(int flags, int flag) {
        return (flags & flag) != 0;
    }
}
