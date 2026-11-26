package com.craisinlord.talkbox.client.render;

public final class UiColors {
    public static final int WHITE = 0xFFFFFFFF;
    public static final int LABEL_SEE_THROUGH = 0x20FFFFFF;
    public static final int LABEL_TITLE = 0xFFC8C8D0;
    public static final int LABEL_TITLE_SEE_THROUGH = 0x20C8C8D0;
    public static final int MARKER_QUEST = 0xFFFFC832;
    public static final int MARKER_TURN_IN = 0xFFFFF060;
    public static final int MARKER_DIALOGUE = 0xFFE8E8F0;
    public static final int MARKER_OUTLINE = 0xFF2A1A00;
    public static final int BACKLOG_DIM = 0xB0000000;
    public static final int BACKLOG_HINT = 0xFF9A9CAB;
    public static final int TOAST_TITLE = 0xFFFFFF55;
    public static final int TOAST_SUBTITLE = 0xFFFFFFFF;
    public static final int SCREEN_TEXT = 0xFFF2F2F7;
    public static final int SCREEN_MUTED = 0xFF9A9CAB;
    public static final int CHOICE_HIGHLIGHT = 0x30FFFFFF;
    public static final int TRANSPARENT = 0x00000000;
    public static final int BLACK = 0xFF000000;
    public static final int ROW_HOVER = 0x18FFFFFF;
    public static final int ROW_SELECTED = 0x38FFFFFF;
    public static final float DIM_ICON_SHADE = 0.4f;
    public static final float NO_TINT = 1f;
    public static final int SCREEN_SHADE = 0x60000000;
    public static final int STOCK_BADGE = 0xC0202028;
    public static final int STOCK_TEXT = 0xFFFFE08A;
    public static final int SOLD_OUT_TEXT = 0xFFFF6B6B;
    public static final int LOCKED_TEXT = 0xFF8A8C99;
    public static final int RESULT_SUCCESS = 0xFF7CFC8A;
    public static final int RESULT_FAILURE = 0xFFFF6B6B;
    public static final int CANNOT_AFFORD = 0xFFFF8080;
    public static final int ARROW = 0xFFD8D8E0;
    public static final int BUTTON_FILL = 0x38FFFFFF;
    public static final int BUTTON_HOVER = 0x60FFFFFF;
    public static final int QUEST_TIMER = 0xFFFFC857;
    public static final int QUEST_FAILED = 0xFFFF6B6B;
    public static final int WAYPOINT = 0xFF6BD6FF;
    public static final int WAYPOINT_LABEL = 0xFFE8F6FF;
    public static final int BUTTON_DISABLED = 0x20FFFFFF;
    public static final int BUTTON_TEXT = 0xFFFFFFFF;
    public static final int BUTTON_TEXT_DISABLED = 0xFF7A7C88;
    public static final int SUBTITLE_BACKGROUND = 0xA0000000;
    public static final int SKIP_TRACK = 0x80000000;
    public static final int SKIP_FILL = 0xFFFFFFFF;
    public static final int SKIP_TEXT = 0xFFE0E0E8;
    public static final int DEBUG_BACKGROUND = 0xB0101018;
    public static final int DEBUG_TITLE = 0xFFFFD866;
    public static final int DEBUG_TEXT = 0xFFD0D2DC;
    public static final int DEBUG_HINT = 0xFF8A8C99;
    public static final int RELATIONSHIP_TRACK = 0x60000000;
    public static final int RELATIONSHIP_TICK = 0x90FFFFFF;
    public static final int RELATIONSHIP_MARKER = 0xFFFFFFFF;
    public static final int RELATIONSHIP_LOW = 0xFFE05A5A;
    public static final int RELATIONSHIP_GIFT = 0xFFFF7FAF;
    public static final int RELATIONSHIP_RULE = 0x40FFFFFF;
    public static final int MIN_FONT_ALPHA = 4;

    private UiColors() {}

    public static int alpha(int argb) {
        return argb >>> 24;
    }

    public static int fade(int argb, float factor) {
        if (factor >= 1f) {
            return argb;
        }
        int alpha = Math.round(alpha(argb) * Math.max(0f, factor));
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    public static boolean visibleText(int argb) {
        return alpha(argb) >= MIN_FONT_ALPHA;
    }

    public static int backgroundAlpha(float opacity) {
        return Math.round(Math.max(0f, Math.min(1f, opacity)) * 255f) << 24;
    }
}
