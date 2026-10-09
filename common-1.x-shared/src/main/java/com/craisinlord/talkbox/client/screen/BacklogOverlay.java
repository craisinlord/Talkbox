package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public final class BacklogOverlay {
    public static final int MARGIN = 24;
    public static final int ENTRY_GAP = 4;
    public static final int SCROLL_STEP_LINES = 3;
    private static final Component TITLE = Component.translatableWithFallback("talkbox.screen.backlog.title", "Backlog");
    private static final Component EMPTY = Component.translatableWithFallback("talkbox.screen.backlog.empty",
            "Nothing has been said yet.");
    private static final Component HINT = Component.translatableWithFallback("talkbox.screen.backlog.hint",
            "Scroll to read, Esc to return");

    private final ThemeRenderer themeRenderer;
    private final List<Row> rows = new ArrayList<>();
    private List<BacklogEntry> cachedEntries;
    private int cachedSize = -1;
    private int cachedWidth = -1;
    private boolean wasOpen;
    private int scrollFromBottom;

    public BacklogOverlay(ThemeRenderer themeRenderer) {
        this.themeRenderer = themeRenderer;
    }

    public boolean sync(boolean open) {
        if (open && !wasOpen) {
            scrollFromBottom = 0;
        }
        wasOpen = open;
        return open;
    }

    public void scroll(double delta, Font font) {
        scrollFromBottom = Math.max(0, scrollFromBottom + (int) Math.signum(delta) * SCROLL_STEP_LINES * font.lineHeight);
    }

    public void render(GuiGraphics graphics, Font font, ThemeDefinition theme, List<BacklogEntry> entries, int width,
            int height) {
        graphics.fill(0, 0, width, height, UiColors.BACKLOG_DIM);
        int x = MARGIN;
        int y = MARGIN;
        int w = width - MARGIN * 2;
        int h = height - MARGIN * 2;
        themeRenderer.box(graphics, theme, x, y, w, h, 1f);
        Insets padding = theme.padding();
        int innerX = x + padding.left();
        int innerWidth = w - padding.horizontal();
        int top = y + padding.top() + font.lineHeight + ENTRY_GAP;
        int bottom = y + h - padding.bottom() - font.lineHeight - ENTRY_GAP;
        graphics.drawString(font, TITLE, innerX, y + padding.top(), theme.nameColor(), false);
        graphics.drawString(font, HINT, innerX, bottom + ENTRY_GAP, UiColors.BACKLOG_HINT, false);
        if (entries.isEmpty()) {
            graphics.drawString(font, EMPTY, innerX, top, theme.textColor(), false);
            return;
        }
        rebuild(font, entries, innerWidth);
        int contentHeight = rows.size() * font.lineHeight;
        int viewHeight = bottom - top;
        scrollFromBottom = Math.min(scrollFromBottom, Math.max(0, contentHeight - viewHeight));
        int startY = bottom - contentHeight + scrollFromBottom;
        graphics.enableScissor(innerX, top, innerX + innerWidth, bottom);
        for (int i = 0; i < rows.size(); i++) {
            int rowY = startY + i * font.lineHeight;
            if (rowY + font.lineHeight < top || rowY > bottom) {
                continue;
            }
            Row row = rows.get(i);
            graphics.drawString(font, row.text(), innerX, rowY, row.speaker() ? row.color() : theme.textColor(), false);
        }
        graphics.disableScissor();
    }

    private void rebuild(Font font, List<BacklogEntry> entries, int width) {
        if (entries == cachedEntries && entries.size() == cachedSize && width == cachedWidth) {
            return;
        }
        cachedEntries = entries;
        cachedSize = entries.size();
        cachedWidth = width;
        rows.clear();
        for (BacklogEntry entry : entries) {
            if (!entry.speaker().isEmpty()) {
                rows.add(new Row(Component.literal(entry.speaker()).getVisualOrderText(), true, entry.speakerColor()));
            }
            for (FormattedCharSequence line : font.split(FormattedText.of(entry.text()), width)) {
                rows.add(new Row(line, false, 0));
            }
        }
    }

    private record Row(FormattedCharSequence text, boolean speaker, int color) {}
}
