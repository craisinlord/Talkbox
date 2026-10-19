package com.craisinlord.talkbox.core.sequence.net;

public final class SequenceNetLimits {
    public static final int MAX_CUES_PER_BATCH = 64;
    public static final int MAX_BATCH_BYTES = 24_000;
    public static final int MAX_TIME_MS = 3_600_000;
    public static final int MAX_DURATION_MS = 600_000;
    public static final int MAX_TITLE_CHARS = 512;
    public static final int MAX_LINE_CHARS = 4_096;
    public static final int MAX_TRANSLATE_KEY_CHARS = 256;
    public static final int MAX_BARRIERS = 4_096;
    public static final double MAX_COORDINATE = 30_000_000;
    public static final float MAX_FOV = 170f;
    public static final float MAX_SHAKE = 45f;
    public static final int MAX_MUSIC_FADE_TICKS = 6_000;

    private SequenceNetLimits() {}

    public static int clampTime(double seconds) {
        return (int) Math.max(0, Math.min(MAX_TIME_MS, Math.round(seconds * 1000.0)));
    }

    public static int clampDuration(double seconds) {
        return (int) Math.max(0, Math.min(MAX_DURATION_MS, Math.round(seconds * 1000.0)));
    }

    public static String clip(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxChars) {
            return text;
        }
        int end = maxChars;
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end);
    }
}
