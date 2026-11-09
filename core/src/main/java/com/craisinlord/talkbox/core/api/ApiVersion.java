package com.craisinlord.talkbox.core.api;

public final class ApiVersion {
    private static final int MAJOR = 1;
    private static final int MINOR = 0;

    private ApiVersion() {}

    public static int major() {
        return MAJOR;
    }

    public static int minor() {
        return MINOR;
    }

    public static boolean isAtLeast(int major, int minor) {
        return MAJOR == major && MINOR >= minor;
    }
}
