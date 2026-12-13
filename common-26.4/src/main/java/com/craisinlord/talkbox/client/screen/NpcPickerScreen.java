package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.input.TalkboxKeys;
import com.craisinlord.talkbox.client.render.TbGraphics;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.wand.NpcPickerModel;
import com.craisinlord.talkbox.core.net.message.OpenNpcPicker;
import com.craisinlord.talkbox.core.net.message.PickNpc;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class NpcPickerScreen extends Screen {
    public static final int MAX_PANEL_WIDTH = 300;
    public static final int MAX_PANEL_HEIGHT = 260;
    public static final int MARGIN = 16;
    public static final int GAP = 6;
    public static final int ROW_GAP = 4;
    public static final int FIELD_HEIGHT = 16;
    public static final int MAX_SEARCH_LENGTH = 64;
    public static final int SCROLL_ROWS = 3;
    private static final Component TITLE = Component.translatableWithFallback("talkbox.wand.title", "Choose an NPC");
    private static final Component SEARCH = Component.translatableWithFallback("talkbox.wand.search", "Search by name or id");
    private static final Component EMPTY = Component.translatableWithFallback("talkbox.wand.empty", "No NPC definitions are loaded.");
    private static final Component NO_MATCH = Component.translatableWithFallback("talkbox.wand.no_match", "Nothing found.");
    private static final Component BIND = Component.translatableWithFallback("talkbox.wand.bind", "Bind");
    private static final Component UNBIND = Component.translatableWithFallback("talkbox.wand.unbind", "Unbind");
    private static final Component SET_WAND = Component.translatableWithFallback("talkbox.wand.set_wand", "Set on wand");
    private static final Component CLEAR_WAND = Component.translatableWithFallback("talkbox.wand.clear_wand", "Clear wand");

    private final TalkboxClientController controller;
    private final NpcPickerModel model;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final TalkboxButton applyButton = new TalkboxButton();
    private final TalkboxButton clearButton = new TalkboxButton();
    private final TalkboxButton wandButton = new TalkboxButton();
    private EditBox search;
    private int firstRow;
    private int visibleRows = 1;
    private int listX;
    private int listTop;
    private int listWidth;

    public NpcPickerScreen(TalkboxClientController controller, NpcPickerModel model) {
        super(TITLE);
        this.controller = controller;
        this.model = model;
    }

    @Override
    protected void init() {
        String previous = search == null ? "" : search.getValue();
        search = new EditBox(font, 0, 0, 100, FIELD_HEIGHT, SEARCH);
        search.setHint(SEARCH);
        search.setMaxLength(MAX_SEARCH_LENGTH);
        search.setValue(previous);
        search.setResponder(this::searched);
        addWidget(search);
        setInitialFocus(search);
        firstRow = -1;
    }

    private void searched(String text) {
        model.search(text);
        firstRow = -1;
    }

    private ThemeDefinition theme() {
        return controller.content().theme(controller.serverSettings().defaultTheme(), null);
    }

    private int rowHeight() {
        return font.lineHeight * 2 + ROW_GAP;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor source) {
        int mouseX = source.mouseX();
        int mouseY = source.mouseY();
        float partialTick = source.partialTicks();
        super.extractRenderState(source);
        TbGraphics graphics = new TbGraphics(source);
        ThemeDefinition theme = theme();
        Insets padding = theme.padding();
        int panelWidth = Math.min(MAX_PANEL_WIDTH, width - MARGIN * 2);
        int panelHeight = Math.min(MAX_PANEL_HEIGHT, height - MARGIN * 2);
        int panelX = (width - panelWidth) / 2;
        int panelY = (height - panelHeight) / 2;
        themeRenderer.box(graphics, theme, panelX, panelY, panelWidth, panelHeight, 1f);
        listX = panelX + padding.left();
        listWidth = panelWidth - padding.horizontal();
        int y = panelY + padding.top();
        graphics.text(font, TITLE, listX, y, theme.nameColor());
        y += font.lineHeight + 2;
        graphics.text(font, font.plainSubstrByWidth(subtitle(), listWidth), listX, y, theme.choiceColors().dimmed());
        y += font.lineHeight + GAP;
        search.setX(listX);
        search.setY(y);
        search.setWidth(listWidth);
        search.extractRenderState(source);
        listTop = y + FIELD_HEIGHT + GAP;
        int buttonsY = panelY + panelHeight - padding.bottom() - TalkboxButton.HEIGHT;
        boolean cut = model.hiddenByLimit() > 0;
        int listBottom = buttonsY - GAP - (cut ? font.lineHeight + GAP : 0);
        visibleRows = Math.max(1, (listBottom - listTop) / rowHeight());
        if (cut) {
            graphics.text(font, Component.translatableWithFallback("talkbox.wand.more", "%s more not shown; use /talkbox wand <npc>",
                    model.hiddenByLimit()), listX, listBottom + GAP, UiColors.SCREEN_MUTED);
        }
        renderRows(graphics, theme, mouseX, mouseY);
        renderButtons(graphics, buttonsY, mouseX, mouseY);
    }

    private String subtitle() {
        String bound = model.current() == null
                ? Component.translatableWithFallback("talkbox.wand.none", "none").getString() : model.current().toString();
        return model.target().isWand()
                ? Component.translatableWithFallback("talkbox.wand.subtitle_wand", "Wand preset: %s", bound).getString()
                : Component.translatableWithFallback("talkbox.wand.subtitle", "%s, bound to: %s", model.label(), bound).getString();
    }

    private void renderRows(TbGraphics graphics, ThemeDefinition theme, int mouseX, int mouseY) {
        List<OpenNpcPicker.Entry> rows = model.rows();
        if (rows.isEmpty()) {
            graphics.text(font, model.noContent() ? EMPTY : NO_MATCH, listX, listTop, theme.textColor());
            return;
        }
        if (firstRow < 0) {
            firstRow = 0;
            showSelected();
        }
        firstRow = Math.max(0, Math.min(firstRow, rows.size() - visibleRows));
        int hovered = rowAt(mouseX, mouseY);
        for (int i = firstRow; i < Math.min(rows.size(), firstRow + visibleRows); i++) {
            OpenNpcPicker.Entry entry = rows.get(i);
            int y = listTop + (i - firstRow) * rowHeight();
            boolean selected = i == model.selectedIndex();
            if (selected || i == hovered) {
                graphics.fill(listX, y, listX + listWidth, y + rowHeight(), selected ? UiColors.ROW_SELECTED : UiColors.ROW_HOVER);
            }
            boolean current = entry.id().equals(model.current());
            String name = entry.name().isEmpty() ? entry.id().toString() : entry.name();
            graphics.text(font, font.plainSubstrByWidth(name, listWidth - ROW_GAP * 2), listX + ROW_GAP, y + ROW_GAP / 2,
                    current ? theme.nameColor() : theme.textColor());
            graphics.text(font, font.plainSubstrByWidth(entry.id().toString(), listWidth - ROW_GAP * 2), listX + ROW_GAP,
                    y + ROW_GAP / 2 + font.lineHeight, theme.choiceColors().dimmed());
        }
    }

    private void renderButtons(TbGraphics graphics, int y, int mouseX, int mouseY) {
        boolean wand = model.target().isWand();
        Component apply = wand ? SET_WAND : BIND;
        Component clear = wand ? CLEAR_WAND : UNBIND;
        int applyWidth = TalkboxButton.widthFor(font, apply);
        int wandWidth = TalkboxButton.widthFor(font, SET_WAND);
        applyButton.place(listX + listWidth - applyWidth, y, applyWidth);
        wandButton.place(listX + listWidth - applyWidth - GAP - wandWidth, y, wandWidth);
        clearButton.place(listX, y, TalkboxButton.widthFor(font, clear));
        applyButton.setEnabled(model.canApply());
        wandButton.setVisible(!wand);
        wandButton.setEnabled(model.canSetWand());
        clearButton.setVisible(model.canClear());
        applyButton.render(graphics, font, apply, mouseX, mouseY, 1f);
        wandButton.render(graphics, font, SET_WAND, mouseX, mouseY, 1f);
        clearButton.render(graphics, font, clear, mouseX, mouseY, 1f);
    }

    private int rowAt(double mouseX, double mouseY) {
        if (mouseX < listX || mouseX >= listX + listWidth || mouseY < listTop || mouseY >= listTop + visibleRows * rowHeight()) {
            return -1;
        }
        int row = Math.max(0, firstRow) + (int) ((mouseY - listTop) / rowHeight());
        return row < model.rows().size() ? row : -1;
    }

    private void showSelected() {
        int selected = Math.max(0, model.selectedIndex());
        if (selected < firstRow) {
            firstRow = selected;
        } else if (selected >= firstRow + visibleRows) {
            firstRow = selected - visibleRows + 1;
        }
    }

    private boolean send(Optional<PickNpc> pick) {
        pick.ifPresent(message -> {
            controller.pickNpc(message);
            onClose();
        });
        return true;
    }

    private boolean click(double mouseX, double mouseY) {
        if (applyButton.clicked(mouseX, mouseY)) {
            return send(model.apply());
        }
        if (wandButton.clicked(mouseX, mouseY)) {
            return send(model.setWand());
        }
        if (clearButton.clicked(mouseX, mouseY)) {
            return send(model.clear());
        }
        int row = rowAt(mouseX, mouseY);
        if (row < 0) {
            return false;
        }
        return !model.click(row, Util.getMillis()) || send(model.apply());
    }

    private boolean press(int key) {
        int delta = key == InputConstants.KEY_UP ? -1 : key == InputConstants.KEY_DOWN ? 1
                : TalkboxKeys.isPageUp(key) ? -visibleRows : TalkboxKeys.isPageDown(key) ? visibleRows : 0;
        if (delta != 0) {
            model.move(delta);
            showSelected();
            return true;
        }
        return TalkboxKeys.isConfirm(key) && send(model.apply());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return event.button() == TalkboxKeys.MOUSE_PRIMARY && click(event.x(), event.y()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return press(event.key()) || super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        firstRow = Math.max(0, firstRow - (int) Math.signum(scrollY) * SCROLL_ROWS);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
