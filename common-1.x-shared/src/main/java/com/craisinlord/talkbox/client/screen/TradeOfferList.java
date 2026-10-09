package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.trade.client.TradeRow;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class TradeOfferList {
    public static final int ROW_HEIGHT = 22;
    public static final int ICON_STEP = 18;
    public static final int ROW_PADDING = 3;
    public static final int MAX_ROW_RESULTS = 3;
    public static final int SCROLLBAR_WIDTH = 2;
    public static final String ARROW = "→";
    public static final String MORE_PREFIX = "+";
    public static final String STOCK_PREFIX = "×";
    private static final Component SOLD_OUT = Component.translatableWithFallback("talkbox.trade.sold_out", "Sold out");
    private static final Component LOCKED = Component.translatableWithFallback("talkbox.trade.locked", "Locked");

    private final TradeItems items;
    private int x;
    private int y;
    private int width;
    private int height;
    private int scroll;
    private int rowCount;
    private ItemStack hoveredStack = ItemStack.EMPTY;
    private int hoveredRow = TalkboxScreenConstants.NONE;
    private boolean dim;

    public TradeOfferList(TradeItems items) {
        this.items = items;
    }

    public void place(int left, int top, int listWidth, int listHeight) {
        x = left;
        y = top;
        width = listWidth;
        height = listHeight;
    }

    public int visibleRows() {
        return Math.max(1, height / ROW_HEIGHT);
    }

    public void scroll(double delta) {
        scroll = clampScroll(scroll - (int) Math.signum(delta));
    }

    public void ensureVisible(int index) {
        if (index < 0) {
            return;
        }
        if (index < scroll) {
            scroll = index;
        } else if (index >= scroll + visibleRows()) {
            scroll = index - visibleRows() + 1;
        }
        scroll = clampScroll(scroll);
    }

    public void render(GuiGraphics graphics, Font font, ThemeDefinition theme, List<TradeRow> rows, int mouseX, int mouseY, long nowMs) {
        rowCount = rows.size();
        scroll = clampScroll(scroll);
        hoveredStack = ItemStack.EMPTY;
        hoveredRow = hitTest(mouseX, mouseY);
        graphics.enableScissor(x, y, x + width, y + height);
        for (int i = 0; i < visibleRows() + 1 && i + scroll < rows.size(); i++) {
            TradeRow row = rows.get(i + scroll);
            renderRow(graphics, font, theme, row, y + i * ROW_HEIGHT, mouseX, mouseY, nowMs, i + scroll == hoveredRow);
        }
        graphics.disableScissor();
        if (rows.size() > visibleRows()) {
            int trackHeight = height;
            int thumb = Math.max(ROW_HEIGHT / 2, trackHeight * visibleRows() / rows.size());
            int maxScroll = rows.size() - visibleRows();
            int thumbY = y + (trackHeight - thumb) * scroll / Math.max(1, maxScroll);
            graphics.fill(x + width - SCROLLBAR_WIDTH, thumbY, x + width, thumbY + thumb, UiColors.ROW_SELECTED);
        }
    }

    private void renderRow(GuiGraphics graphics, Font font, ThemeDefinition theme, TradeRow row, int top, int mouseX, int mouseY,
            long nowMs, boolean hovered) {
        int right = x + width - SCROLLBAR_WIDTH - ROW_PADDING;
        if (row.selected()) {
            graphics.fill(x, top, x + width - SCROLLBAR_WIDTH, top + ROW_HEIGHT, UiColors.ROW_SELECTED);
        } else if (hovered) {
            graphics.fill(x, top, x + width - SCROLLBAR_WIDTH, top + ROW_HEIGHT, UiColors.ROW_HOVER);
        }
        int iconY = top + (ROW_HEIGHT - TradeItems.ICON_SIZE) / 2;
        int textY = top + (ROW_HEIGHT - font.lineHeight) / 2 + 1;
        int cursor = x + ROW_PADDING;
        dim = row.dimmed();
        for (CostLine cost : row.costs()) {
            cursor = drawCost(graphics, font, cost, cursor, iconY, textY, mouseX, mouseY, nowMs, theme);
        }
        int arrowColor = row.dimmed() ? theme.choiceColors().dimmed() : UiColors.ARROW;
        graphics.drawString(font, ARROW, cursor + 1, textY, arrowColor, false);
        cursor += font.width(ARROW) + ROW_PADDING * 2;
        List<ResultLine> results = row.results();
        for (int i = 0; i < results.size() && i < MAX_ROW_RESULTS; i++) {
            cursor = drawResult(graphics, font, results.get(i), cursor, iconY, textY, mouseX, mouseY, theme);
        }
        if (results.size() > MAX_ROW_RESULTS) {
            graphics.drawString(font, MORE_PREFIX + (results.size() - MAX_ROW_RESULTS), cursor, textY, theme.textColor(), false);
        }
        Component badge = badge(row);
        if (badge != null) {
            int badgeWidth = font.width(badge) + ROW_PADDING * 2;
            int color = row.soldOut() ? UiColors.SOLD_OUT_TEXT : row.locked() ? UiColors.LOCKED_TEXT : UiColors.STOCK_TEXT;
            graphics.fill(right - badgeWidth, textY - 2, right, textY + font.lineHeight, UiColors.STOCK_BADGE);
            graphics.drawString(font, badge, right - badgeWidth + ROW_PADDING, textY, color, false);
        }
    }

    private int drawCost(GuiGraphics graphics, Font font, CostLine cost, int cursor, int iconY, int textY, int mouseX, int mouseY,
            long nowMs, ThemeDefinition theme) {
        if (cost.isCurrency()) {
            String text = cost.amount() + " " + items.costName(cost, nowMs).getString();
            graphics.drawString(font, text, cursor, textY, !cost.enough() ? UiColors.CANNOT_AFFORD : dim ? theme.choiceColors().dimmed() : theme.textColor(), false);
            return cursor + font.width(text) + ROW_PADDING;
        }
        ItemStack stack = items.cost(cost, nowMs);
        drawStack(graphics, font, stack, cost.amount(), cursor, iconY, mouseX, mouseY);
        if (!cost.enough()) {
            graphics.fill(cursor, iconY + TradeItems.ICON_SIZE, cursor + TradeItems.ICON_SIZE, iconY + TradeItems.ICON_SIZE + 1,
                    UiColors.CANNOT_AFFORD);
        }
        return cursor + ICON_STEP;
    }

    private int drawResult(GuiGraphics graphics, Font font, ResultLine result, int cursor, int iconY, int textY, int mouseX, int mouseY,
            ThemeDefinition theme) {
        if (result.isCurrency()) {
            String text = result.amount() + " " + items.resultName(result).getString();
            graphics.drawString(font, text, cursor, textY, theme.textColor(), false);
            return cursor + font.width(text) + ROW_PADDING;
        }
        drawStack(graphics, font, items.result(result), result.amount(), cursor, iconY, mouseX, mouseY);
        return cursor + ICON_STEP;
    }

    void drawStack(GuiGraphics graphics, Font font, ItemStack stack, long amount, int left, int top, int mouseX, int mouseY) {
        if (dim) {
            graphics.setColor(UiColors.DIM_ICON_SHADE, UiColors.DIM_ICON_SHADE, UiColors.DIM_ICON_SHADE, UiColors.NO_TINT);
        }
        graphics.renderItem(stack, left, top);
        graphics.renderItemDecorations(font, stack, left, top, amount > 1 ? Long.toString(amount) : null);
        if (dim) {
            graphics.setColor(UiColors.NO_TINT, UiColors.NO_TINT, UiColors.NO_TINT, UiColors.NO_TINT);
        }
        if (mouseX >= left && mouseX < left + TradeItems.ICON_SIZE && mouseY >= top && mouseY < top + TradeItems.ICON_SIZE
                && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            hoveredStack = stack;
        }
    }

    private static Component badge(TradeRow row) {
        if (row.locked()) {
            return LOCKED;
        }
        if (row.soldOut()) {
            return SOLD_OUT;
        }
        return row.stock() > 0 ? Component.literal(STOCK_PREFIX + row.stock()) : null;
    }

    public int hitTest(double mouseX, double mouseY) {
        if (mouseX < x || mouseX >= x + width - SCROLLBAR_WIDTH || mouseY < y || mouseY >= y + height) {
            return TalkboxScreenConstants.NONE;
        }
        int index = (int) ((mouseY - y) / ROW_HEIGHT) + scroll;
        return index >= 0 && index < rowCount ? index : TalkboxScreenConstants.NONE;
    }

    public int hoveredRow() {
        return hoveredRow;
    }

    public ItemStack hoveredStack() {
        return hoveredStack;
    }

    private int clampScroll(int value) {
        return Math.max(0, Math.min(Math.max(0, rowCount - visibleRows()), value));
    }
}
