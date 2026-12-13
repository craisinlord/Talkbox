package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.input.TalkboxKeys;
import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.MarkupText;
import com.craisinlord.talkbox.client.render.TbGraphics;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.trade.client.ClientTradeModel;
import com.craisinlord.talkbox.core.trade.client.TradeRow;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

public final class TradeScreen extends Screen {
    public static final int MARGIN = 8;
    public static final int MAX_WIDTH = 380;
    public static final int MAX_HEIGHT = 240;
    public static final int GAP = 8;
    public static final int SHIFT_STEP = 8;
    public static final float LIST_FRACTION = 0.55f;
    private static final Component TITLE = Component.translatableWithFallback("talkbox.screen.trade", "Trade");
    private static final Component EMPTY = Component.translatableWithFallback("talkbox.trade.empty", "Nothing for sale right now.");
    private static final Component HINT = Component.translatableWithFallback("talkbox.trade.hint",
            "Arrows: select and quantity, Enter: buy, Esc: leave");

    private final TalkboxClientController controller;
    private final ClientPlatform platform;
    private final ScreenServices services;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final DrawListRenderer drawListRenderer;
    private final TradeItems items;
    private final TradeOfferList list;
    private final TradeDetailPanel details;
    private final MarkupText title;
    private final DrawList drawList = new DrawList();
    private long seenVersion = -1;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;

    public TradeScreen(TalkboxClientController controller, ClientPlatform platform, ScreenServices services) {
        super(TITLE);
        this.controller = controller;
        this.platform = platform;
        this.services = services;
        this.drawListRenderer = new DrawListRenderer(services.styles(), services.metrics());
        this.items = new TradeItems(platform);
        this.list = new TradeOfferList(items);
        this.details = new TradeDetailPanel(items, platform, drawListRenderer,
                new MarkupText(services.metrics(), platform::playerName, () -> controller.preferences().cleanFont(),
                        controller::defaultFrameOptions));
        this.title = new MarkupText(services.metrics(), platform::playerName, () -> controller.preferences().cleanFont(),
                controller::defaultFrameOptions);
    }

    private ClientTradeModel model() {
        return controller.trade();
    }

    private ThemeDefinition theme() {
        if (controller.conversation().isActive()) {
            return controller.conversation().theme();
        }
        return controller.content().theme(controller.serverSettings().defaultTheme(), null);
    }

    @Override
    public void tick() {
        services.hud().setHidden(true);
        if (model().version() != seenVersion) {
            seenVersion = model().version();
            list.ensureVisible(model().selectedIndex());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor source) {
        new TbGraphics(source).fill(0, 0, width, height, UiColors.SCREEN_SHADE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor source) {
        int mouseX = source.mouseX();
        int mouseY = source.mouseY();
        float partialTick = source.partialTicks();
        super.extractRenderState(source);
        TbGraphics graphics = new TbGraphics(source);
        long now = Util.getMillis();
        ThemeDefinition theme = theme();
        Insets padding = theme.padding();
        layout();
        themeRenderer.box(graphics, theme, panelX, panelY, panelWidth, panelHeight, 1f);
        int innerX = panelX + padding.left();
        int innerY = panelY + padding.top();
        int innerWidth = panelWidth - padding.horizontal();
        int titleHeight = renderTitle(graphics, theme, innerX, innerY, innerWidth, now);
        int contentY = innerY + titleHeight + GAP;
        int contentHeight = panelY + panelHeight - padding.bottom() - contentY - font.lineHeight - GAP / 2;
        int listWidth = Math.round(innerWidth * LIST_FRACTION);
        list.place(innerX, contentY, listWidth, contentHeight);
        details.place(innerX + listWidth + GAP, contentY, innerWidth - listWidth - GAP, contentHeight);
        List<TradeRow> rows = model().rows();
        if (rows.isEmpty()) {
            graphics.text(font, EMPTY, innerX, contentY, theme.choiceColors().dimmed());
        } else {
            list.render(graphics, font, theme, rows, mouseX, mouseY, now);
        }
        graphics.fill(innerX + listWidth + GAP / 2, contentY, innerX + listWidth + GAP / 2 + 1, contentY + contentHeight,
                UiColors.ROW_HOVER);
        details.render(graphics, font, theme, model().details(), model().pending(), model().lastResult(), mouseX, mouseY, now);
        graphics.text(font, font.plainSubstrByWidth(HINT.getString(), innerWidth), innerX,
                panelY + panelHeight - padding.bottom() - font.lineHeight, UiColors.SCREEN_MUTED);
        renderTooltips(graphics, rows, mouseX, mouseY);
    }

    private int renderTitle(TbGraphics graphics, ThemeDefinition theme, int x, int y, int width, long now) {
        String text = model().title();
        if (model().titleKey() != null && !model().titleKey().isEmpty()) {
            text = platform.translate(model().titleKey(), text);
        }
        if (text == null || text.isEmpty()) {
            text = TITLE.getString();
        }
        title.layout(text, width, 1f, theme.nameColor(), LayoutOptions.Alignment.LEFT, null);
        title.fill(drawList, now);
        drawListRenderer.render(graphics, drawList, x, y, 1f);
        return Math.max(font.lineHeight, (int) Math.ceil(title.height()));
    }

    private void renderTooltips(TbGraphics graphics, List<TradeRow> rows, int mouseX, int mouseY) {
        ItemStack stack = !list.hoveredStack().isEmpty() ? list.hoveredStack() : details.hoveredStack();
        if (!stack.isEmpty()) {
            graphics.itemTooltip(font, stack, mouseX, mouseY);
            return;
        }
        int hovered = list.hoveredRow();
        if (hovered >= 0 && hovered < rows.size() && rows.get(hovered).locked()) {
            TradeRow row = rows.get(hovered);
            String hint = row.hintKey() == null || row.hintKey().isEmpty() ? row.hint() : platform.translate(row.hintKey(), row.hint());
            if (hint != null && !hint.isEmpty()) {
                graphics.tooltip(font, Component.literal(hint), mouseX, mouseY);
            }
        }
    }

    private void layout() {
        panelWidth = Math.min(width - MARGIN * 2, MAX_WIDTH);
        panelHeight = Math.min(height - MARGIN * 2, MAX_HEIGHT);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (TalkboxKeys.isEscape(keyCode)) {
            close();
            return true;
        }
        int step = event.hasShiftDown() ? SHIFT_STEP : 1;
        if (TalkboxKeys.isUp(keyCode)) {
            controller.tradeMoveSelection(-1);
            list.ensureVisible(model().selectedIndex());
            return true;
        }
        if (TalkboxKeys.isDown(keyCode)) {
            controller.tradeMoveSelection(1);
            list.ensureVisible(model().selectedIndex());
            return true;
        }
        if (TalkboxKeys.isLeft(keyCode)) {
            controller.tradeAdjustQuantity(-step);
            return true;
        }
        if (TalkboxKeys.isRight(keyCode)) {
            controller.tradeAdjustQuantity(step);
            return true;
        }
        if (TalkboxKeys.isMax(keyCode)) {
            controller.tradeSetMaxQuantity();
            return true;
        }
        if (TalkboxKeys.isMin(keyCode)) {
            controller.tradeSetQuantity(1);
            return true;
        }
        if (TalkboxKeys.isConfirm(keyCode)) {
            controller.tradePurchase();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (event.button() != TalkboxKeys.MOUSE_PRIMARY) {
            return super.mouseClicked(event, doubleClick);
        }
        int row = list.hitTest(mouseX, mouseY);
        if (row != TalkboxScreenConstants.NONE) {
            controller.tradeSelect(row);
            return true;
        }
        if (details.minus().clicked(mouseX, mouseY)) {
            controller.tradeAdjustQuantity(event.hasShiftDown() ? -SHIFT_STEP : -1);
            return true;
        }
        if (details.plus().clicked(mouseX, mouseY)) {
            controller.tradeAdjustQuantity(event.hasShiftDown() ? SHIFT_STEP : 1);
            return true;
        }
        if (details.max().clicked(mouseX, mouseY)) {
            controller.tradeSetMaxQuantity();
            return true;
        }
        if (details.buy().clicked(mouseX, mouseY)) {
            controller.tradePurchase();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (list.hitTest(mouseX, mouseY) != TalkboxScreenConstants.NONE || scrollY != 0) {
            list.scroll(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        close();
    }

    private void close() {
        if (!controller.tradeClose()) {
            super.onClose();
        }
    }

    @Override
    public void removed() {
        items.clear();
        services.hud().setHidden(false);
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
