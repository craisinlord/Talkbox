package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.input.TalkboxKeys;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public final class DebugOverlay {
    public static final int MARGIN = 4;
    public static final int PADDING = 4;
    public static final int WIDTH = 220;
    public static final int MAX_VISIBLE_ROWS = 16;
    public static final float TEXT_SCALE = 0.75f;
    private static final Component TITLE = Component.translatableWithFallback("talkbox.debug.title", "Talkbox trace");
    private static final Component HINT = Component.translatableWithFallback("talkbox.debug.hint",
            "PgUp/PgDn scroll, /talkbox debug to hide");
    private static final Component EMPTY = Component.translatableWithFallback("talkbox.debug.empty", "Waiting for trace events...");

    private final TalkboxClientController controller;
    private final List<FormattedCharSequence> rows = new ArrayList<>();
    private List<String> source = List.of();
    private int builtWidth = -1;
    private int scroll;
    private boolean upHeld;
    private boolean downHeld;

    public DebugOverlay(TalkboxClientController controller) {
        this.controller = controller;
    }

    public void tick() {
        if (!controller.debugEnabled() || Minecraft.getInstance().screen != null) {
            upHeld = false;
            downHeld = false;
            return;
        }
        boolean up = TalkboxKeys.isPhysicallyDown(TalkboxKeys.DEBUG_SCROLL_UP);
        boolean down = TalkboxKeys.isPhysicallyDown(TalkboxKeys.DEBUG_SCROLL_DOWN);
        if (up && !upHeld) {
            scroll(1);
        }
        if (down && !downHeld) {
            scroll(-1);
        }
        upHeld = up;
        downHeld = down;
    }

    public void scroll(int direction) {
        scroll = Math.max(0, Math.min(Math.max(0, rows.size() - MAX_VISIBLE_ROWS), scroll + direction * (MAX_VISIBLE_ROWS / 2)));
    }

    public void render(GuiGraphics graphics, Font font) {
        if (!controller.debugEnabled() || Minecraft.getInstance().options.hideGui) {
            return;
        }
        int innerWidth = Math.round((WIDTH - PADDING * 2) / TEXT_SCALE);
        rebuild(font, innerWidth);
        int lineHeight = Math.round(font.lineHeight * TEXT_SCALE);
        int visible = Math.min(MAX_VISIBLE_ROWS, Math.max(1, rows.size()));
        int height = PADDING * 3 + font.lineHeight + visible * lineHeight + lineHeight;
        int x = MARGIN;
        int y = MARGIN;
        graphics.fill(x, y, x + WIDTH, y + height, UiColors.DEBUG_BACKGROUND);
        graphics.drawString(font, TITLE, x + PADDING, y + PADDING, UiColors.DEBUG_TITLE, false);
        int top = y + PADDING * 2 + font.lineHeight;
        graphics.pose().pushPose();
        graphics.pose().translate(x + PADDING, top, 0f);
        graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1f);
        if (rows.isEmpty()) {
            graphics.drawString(font, EMPTY, 0, 0, UiColors.DEBUG_HINT, false);
        }
        for (int i = 0; i < visible && i + scroll < rows.size(); i++) {
            graphics.drawString(font, rows.get(i + scroll), 0, i * font.lineHeight, UiColors.DEBUG_TEXT, false);
        }
        graphics.drawString(font, HINT, 0, visible * font.lineHeight + PADDING, UiColors.DEBUG_HINT, false);
        graphics.pose().popPose();
    }

    private void rebuild(Font font, int width) {
        List<String> traces = controller.debugTraces();
        if (traces.equals(source) && width == builtWidth) {
            return;
        }
        source = traces;
        builtWidth = width;
        rows.clear();
        for (int i = traces.size() - 1; i >= 0; i--) {
            rows.addAll(font.split(FormattedText.of(traces.get(i)), width));
        }
        scroll = Math.min(scroll, Math.max(0, rows.size() - MAX_VISIBLE_ROWS));
    }
}
