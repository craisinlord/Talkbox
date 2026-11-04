package com.craisinlord.talkbox.core.client.editor;

public record QuickFixLayout(int left, int top, int width, int selectorsY, int toolsY, int editY, int editHeight, int previewY, int previewHeight,
        int statusY, int statusLines, int buttonsY, boolean tools) {
    public static final int BUTTON_HEIGHT = 16;
    public static final int GAP = 4;
    public static final int MAX_WIDTH = 420;
    private static final int MAX_HEIGHT = 320;
    private static final int MARGIN = 8;
    private static final int TOOLS_FROM = 200;
    private static final int FULL_STATUS_FROM = 250;
    private static final int MIN_PREVIEW = 40;
    private static final int FULL_STATUS = 3;

    public static QuickFixLayout of(int screenWidth, int screenHeight, int lineHeight, boolean selectors) {
        int width = Math.max(1, Math.min(MAX_WIDTH, screenWidth - MARGIN * 2));
        int height = Math.min(MAX_HEIGHT, screenHeight - MARGIN * 2);
        int left = (screenWidth - width) / 2;
        int top = Math.max(0, (screenHeight - height) / 2);
        boolean tools = screenHeight >= TOOLS_FROM;
        int y = top + lineHeight + GAP;
        int selectorsY = y;
        y += selectors ? BUTTON_HEIGHT + GAP : 0;
        int statusLines = screenHeight >= FULL_STATUS_FROM ? FULL_STATUS : FULL_STATUS - 1;
        int buttonsY = top + height - BUTTON_HEIGHT;
        int statusY = buttonsY - GAP - statusLines * lineHeight;
        int room = statusY - GAP - y - (tools ? BUTTON_HEIGHT + GAP : 0) - GAP;
        int preview = Math.max(MIN_PREVIEW, room / 2);
        int edit = Math.max(lineHeight * 2 + GAP * 2, room - preview);
        int toolsY = y + edit + GAP;
        int previewY = toolsY + (tools ? BUTTON_HEIGHT + GAP : 0);
        return new QuickFixLayout(left, top, width, selectorsY, toolsY, y, edit, previewY, Math.max(lineHeight, statusY - GAP - previewY), statusY,
                statusLines, buttonsY, tools);
    }

    public int right() {
        return left + width;
    }
}
