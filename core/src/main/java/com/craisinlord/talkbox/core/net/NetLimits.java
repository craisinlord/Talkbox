package com.craisinlord.talkbox.core.net;

public final class NetLimits {
    public static final int MAX_SERVERBOUND_FRAME_BYTES = 30_000;
    public static final int DEFAULT_CLIENTBOUND_FRAME_BYTES = 30_000;
    public static final int MAX_CLIENTBOUND_FRAME_BYTES = 1_000_000;
    // vanilla serverbound custom payload cap, bigger frames go out as seperate chunks
    public static final int MAX_PAYLOAD_BYTES = 32_767;
    public static final int DEFAULT_MAX_ASSEMBLED_BYTES = 1_048_576;
    public static final int DEFAULT_MAX_CHUNK_PARTS = 1_024;
    public static final int DEFAULT_MAX_CONCURRENT_TRANSFERS = 8;
    public static final long DEFAULT_TRANSFER_TIMEOUT_MILLIS = 10_000L;

    public static final int MAX_ID_CHARS = 256;
    public static final int MAX_MOD_VERSION_CHARS = 64;
    public static final int MAX_REASON_CHARS = 512;

    public static final int MAX_SPEAKERS = 32;
    public static final int MAX_LINE_REF_CHARS = 512;
    public static final int MAX_MARKUP_CHARS = 32_768;
    public static final int MAX_TRANSLATE_KEY_CHARS = 256;
    public static final int MAX_MOOD_CHARS = 64;
    public static final int MAX_NAME_CHARS = 128;
    public static final int MAX_PROMPT_CHARS = 1_024;
    public static final int MAX_LINE_CUES = 64;

    public static final int MAX_CHOICES = 9;
    public static final int MAX_CHOICE_KEY_CHARS = 128;
    public static final int MAX_CHOICE_TEXT_CHARS = 512;
    public static final int MAX_LOCKED_HINT_CHARS = 256;
    public static final int MAX_TIMEOUT_TICKS = 72_000;

    public static final int MAX_HAND_IN_COUNT = 4_096;
    public static final int MAX_HAND_IN_ITEMS = 32;
    public static final int MAX_INPUT_CHARS = 256;


    public static final int MAX_STAGE_KEY_CHARS = 128;
    public static final int MAX_CATEGORY_CHARS = 64;
    public static final int MAX_QUEST_TITLE_CHARS = 256;
    public static final int MAX_JOURNAL_CHARS = 8_192;
    public static final int MAX_OBJECTIVES = 32;
    public static final int MAX_OBJECTIVE_KEY_CHARS = 128;
    public static final int MAX_OBJECTIVE_LABEL_CHARS = 256;
    public static final int MAX_OBJECTIVE_AMOUNT = 1_000_000;

    public static final int MAX_MARKERS = 1_024;
    public static final int MAX_SETTINGS_JSON_CHARS = 65_536;
    public static final int MAX_DEBUG_TRACE_CHARS = 8_192;

    private NetLimits() {
    }

    public static int maxUtf8Bytes(int maxChars) {
        long bytes = (long) maxChars * 3L;
        return (int) Math.min(Integer.MAX_VALUE, bytes);
    }
}
