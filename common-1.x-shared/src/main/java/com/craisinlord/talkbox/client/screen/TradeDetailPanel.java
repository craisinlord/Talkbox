package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.MarkupText;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.trade.OfferKind;
import com.craisinlord.talkbox.core.trade.client.ResultMessage;
import com.craisinlord.talkbox.core.trade.client.TradeDetails;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.OfferPayload;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class TradeDetailPanel {
    public static final int LINE_HEIGHT = 18;
    public static final int GAP = 4;
    public static final int QUANTITY_BUTTON = 14;
    public static final int MAX_DESCRIPTION_LINES = 3;
    private static final Component PAY = Component.translatableWithFallback("talkbox.trade.you_pay", "You pay");
    private static final Component GET = Component.translatableWithFallback("talkbox.trade.you_get", "You get");
    private static final Component NOTHING = Component.translatableWithFallback("talkbox.trade.nothing", "Nothing");
    private static final Component BUY = Component.translatableWithFallback("talkbox.trade.buy", "Buy");
    private static final Component SELL = Component.translatableWithFallback("talkbox.trade.sell", "Sell");
    private static final Component MAX = Component.translatableWithFallback("talkbox.trade.max", "Max");
    private static final Component MINUS = Component.literal("-");
    private static final Component PLUS = Component.literal("+");
    private static final Component PENDING = Component.translatableWithFallback("talkbox.trade.pending", "Trading...");
    private static final Component SELECT = Component.translatableWithFallback("talkbox.trade.select", "Select an offer");
    private static final String QUANTITY_KEY = "talkbox.trade.quantity";
    private static final String QUANTITY_FALLBACK = "x%s";
    private static final String TIMES = " × ";

    private final TradeItems items;
    private final ClientPlatform platform;
    private final DrawListRenderer drawListRenderer;
    private final MarkupText description;
    private final DrawList drawList = new DrawList();
    private final TalkboxButton minus = new TalkboxButton();
    private final TalkboxButton plus = new TalkboxButton();
    private final TalkboxButton max = new TalkboxButton();
    private final TalkboxButton buy = new TalkboxButton();
    private ItemStack hoveredStack = ItemStack.EMPTY;
    private int x;
    private int y;
    private int width;
    private int height;

    public TradeDetailPanel(TradeItems items, ClientPlatform platform, DrawListRenderer drawListRenderer, MarkupText description) {
        this.items = items;
        this.platform = platform;
        this.drawListRenderer = drawListRenderer;
        this.description = description;
    }

    public void place(int left, int top, int panelWidth, int panelHeight) {
        x = left;
        y = top;
        width = panelWidth;
        height = panelHeight;
    }

    public void render(GuiGraphics graphics, Font font, ThemeDefinition theme, Optional<TradeDetails> found, boolean pending,
            Optional<ResultMessage> result, int mouseX, int mouseY, long nowMs) {
        hoveredStack = ItemStack.EMPTY;
        int bottom = y + height;
        renderResult(graphics, font, pending, result, bottom - font.lineHeight);
        int controlsY = bottom - font.lineHeight - GAP - TalkboxButton.HEIGHT;
        if (found.isEmpty()) {
            graphics.drawString(font, SELECT, x, y, theme.choiceColors().dimmed(), false);
            hideButtons();
            return;
        }
        TradeDetails details = found.get();
        OfferPayload offer = details.offer();
        int cursor = y;
        String text = text(offer.description(), offer.descriptionKey());
        if (text != null && !text.isEmpty()) {
            description.layout(text, width, 1f, theme.textColor(), LayoutOptions.Alignment.LEFT, null);
            description.fill(drawList, nowMs);
            graphics.enableScissor(x, cursor, x + width, cursor + font.lineHeight * MAX_DESCRIPTION_LINES);
            drawListRenderer.render(graphics, drawList, x, cursor, 1f);
            graphics.disableScissor();
            cursor += Math.min((int) Math.ceil(description.height()), font.lineHeight * MAX_DESCRIPTION_LINES) + GAP;
        }
        if (offer.locked()) {
            String hint = text(offer.hint(), offer.hintKey());
            if (hint != null && !hint.isEmpty()) {
                graphics.drawString(font, font.plainSubstrByWidth(hint, width), x, cursor, UiColors.LOCKED_TEXT, false);
                cursor += font.lineHeight + GAP;
            }
        }
        graphics.drawString(font, PAY, x, cursor, theme.nameColor(), false);
        cursor += font.lineHeight + 1;
        for (CostLine cost : details.totalCosts()) {
            if (cursor + LINE_HEIGHT > controlsY) {
                break;
            }
            ItemStack stack = items.cost(cost, nowMs);
            line(graphics, font, stack, items.costName(cost, nowMs), cost.amount(), cost.enough() ? theme.textColor() : UiColors.CANNOT_AFFORD,
                    cursor, mouseX, mouseY);
            cursor += LINE_HEIGHT;
        }
        cursor += GAP;
        if (cursor + font.lineHeight < controlsY) {
            graphics.drawString(font, GET, x, cursor, theme.nameColor(), false);
            cursor += font.lineHeight + 1;
        }
        if (details.totalResults().isEmpty() && cursor + font.lineHeight < controlsY) {
            graphics.drawString(font, NOTHING, x, cursor, theme.choiceColors().dimmed(), false);
        }
        for (ResultLine gain : details.totalResults()) {
            if (cursor + LINE_HEIGHT > controlsY) {
                break;
            }
            line(graphics, font, items.result(gain), items.resultName(gain), gain.amount(), theme.textColor(), cursor, mouseX, mouseY);
            cursor += LINE_HEIGHT;
        }
        renderControls(graphics, font, theme, details, offer, controlsY, mouseX, mouseY);
    }

    private void renderControls(GuiGraphics graphics, Font font, ThemeDefinition theme, TradeDetails details, OfferPayload offer, int top,
            int mouseX, int mouseY) {
        Component quantity = Component.translatableWithFallback(QUANTITY_KEY, QUANTITY_FALLBACK, details.quantity());
        Component action = offer.kind() == OfferKind.SELL ? SELL : BUY;
        int cursor = x;
        minus.setVisible(true);
        plus.setVisible(true);
        max.setVisible(true);
        buy.setVisible(true);
        minus.place(cursor, top, QUANTITY_BUTTON);
        minus.setEnabled(details.quantity() > 1);
        cursor += QUANTITY_BUTTON + GAP;
        int quantityWidth = Math.max(font.width(quantity), font.width(QUANTITY_FALLBACK) * 2);
        graphics.drawString(font, quantity, cursor + (quantityWidth - font.width(quantity)) / 2, top + (TalkboxButton.HEIGHT - font.lineHeight) / 2 + 1,
                theme.textColor(), false);
        cursor += quantityWidth + GAP;
        plus.place(cursor, top, QUANTITY_BUTTON);
        plus.setEnabled(details.quantity() < details.maxQuantity());
        cursor += QUANTITY_BUTTON + GAP;
        max.place(cursor, top, TalkboxButton.widthFor(font, MAX));
        max.setEnabled(details.quantity() < details.maxQuantity());
        int buyWidth = Math.max(TalkboxButton.widthFor(font, action), width / 4);
        buy.place(x + width - buyWidth, top, buyWidth);
        buy.setEnabled(details.canPurchase());
        minus.render(graphics, font, MINUS, mouseX, mouseY, 1f);
        plus.render(graphics, font, PLUS, mouseX, mouseY, 1f);
        max.render(graphics, font, MAX, mouseX, mouseY, 1f);
        buy.render(graphics, font, action, mouseX, mouseY, 1f);
    }

    private void renderResult(GuiGraphics graphics, Font font, boolean pending, Optional<ResultMessage> result, int top) {
        if (pending) {
            graphics.drawString(font, PENDING, x, top, UiColors.SCREEN_MUTED, false);
            return;
        }
        if (result.isEmpty()) {
            return;
        }
        ResultMessage message = result.get();
        String fallback = message.fallback().isEmpty() ? message.reason() : message.fallback();
        String text = platform.translate(message.translationKey(), fallback);
        graphics.drawString(font, font.plainSubstrByWidth(text == null ? fallback : text, width), x, top,
                message.success() ? UiColors.RESULT_SUCCESS : UiColors.RESULT_FAILURE, false);
    }

    private void line(GuiGraphics graphics, Font font, ItemStack stack, Component name, long amount, int color, int top, int mouseX, int mouseY) {
        int textY = top + (LINE_HEIGHT - font.lineHeight) / 2;
        int textX = x;
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, x, top);
            textX += TradeOfferList.ICON_STEP + GAP / 2;
            if (mouseX >= x && mouseX < x + TradeItems.ICON_SIZE && mouseY >= top && mouseY < top + TradeItems.ICON_SIZE) {
                hoveredStack = stack;
            }
        }
        String label = amount + TIMES + name.getString();
        graphics.drawString(font, font.plainSubstrByWidth(label, x + width - textX), textX, textY, color, false);
    }

    private void hideButtons() {
        minus.setVisible(false);
        plus.setVisible(false);
        max.setVisible(false);
        buy.setVisible(false);
    }

    private String text(String literal, String key) {
        if (key != null && !key.isEmpty()) {
            String fallback = literal == null || literal.isEmpty() ? key : literal;
            String translated = platform.translate(key, fallback);
            return translated == null ? fallback : translated;
        }
        return literal;
    }

    public ItemStack hoveredStack() {
        return hoveredStack;
    }

    public TalkboxButton minus() {
        return minus;
    }

    public TalkboxButton plus() {
        return plus;
    }

    public TalkboxButton max() {
        return max;
    }

    public TalkboxButton buy() {
        return buy;
    }
}
