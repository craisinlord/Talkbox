package com.craisinlord.talkbox.core.facing;

import java.util.Locale;

public enum FacingMode {
    NONE, HEAD, FULL;

    public static FacingMode forPose(String pose) {
        return switch (pose == null ? "" : pose.trim().toLowerCase(Locale.ROOT)) {
            case "sleep" -> NONE;
            case "sit", "lean" -> HEAD;
            default -> FULL;
        };
    }
}
