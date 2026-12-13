package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.input.ControllerScreen;
import com.craisinlord.talkbox.client.input.TalkboxKeys;
import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.core.client.settings.ChoicePicker;
import com.craisinlord.talkbox.core.client.settings.ServerSettingsView;
import com.craisinlord.talkbox.core.client.settings.SettingOption;
import com.craisinlord.talkbox.core.client.settings.SettingsCatalog;
import com.craisinlord.talkbox.core.client.settings.SettingsModel;
import com.craisinlord.talkbox.core.client.settings.SettingsPreview;
import com.craisinlord.talkbox.core.client.settings.SliderSetting;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.ArrayList;
import java.util.List;
import com.craisinlord.talkbox.client.platform.McScreens;
import com.craisinlord.talkbox.client.render.TbGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

public final class SettingsScreen extends Screen implements ControllerScreen {
    public static final int MAX_PANEL_WIDTH = 380;
    public static final int MARGIN = 16;
    public static final int GAP = 6;
    public static final int ROW_HEIGHT = 14;
    public static final int CONTROL_WIDTH = 120;
    public static final int VALUE_WIDTH = 40;
    public static final int TRACK_HEIGHT = 2;
    public static final int KNOB_HALF_WIDTH = 2;
    public static final int PREVIEW_PADDING = 6;
    public static final int DESCRIPTION_LINES = 3;
    public static final int TAB_GAP = 10;
    public static final int SCROLL_STEP = ROW_HEIGHT * 2;
    private static final Component TITLE = Component.translatableWithFallback("talkbox.settings.title", "Talkbox Settings");
    private static final Component TAB_CLIENT = Component.translatableWithFallback("talkbox.settings.tab.client", "Player");
    private static final Component TAB_SERVER = Component.translatableWithFallback("talkbox.settings.tab.server", "Server");
    private static final Component DONE = Component.translatableWithFallback("talkbox.settings.done", "Done");
    private static final Component CANCEL = Component.translatableWithFallback("talkbox.settings.cancel", "Cancel");
    private static final Component RESET_ALL = Component.translatableWithFallback("talkbox.settings.reset_all", "Reset all");
    private static final Component CHOICE_LEFT = Component.literal("< ");
    private static final Component CHOICE_RIGHT = Component.literal(" >");

    private static final Component CHOICE_LIST = Component.literal(" ...");
    private static final int PICKER_COLUMNS = 3;
    private static final int PICKER_PADDING = 14;
    private static final int PICKER_LINES = 3;

    private enum Tab { CLIENT, SERVER }

    private record Entry(SettingOption option, Component header, int y) {}

    private final Screen parent;
    private final TalkboxClientController controller;
    private final SettingsModel model;
    private final SettingsPreview preview;
    private final DrawList previewList = new DrawList();
    private final DrawListRenderer drawListRenderer;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final TalkboxButton doneButton = new TalkboxButton();
    private final TalkboxButton cancelButton = new TalkboxButton();
    private final TalkboxButton resetButton = new TalkboxButton();
    private final List<Entry> entries = new ArrayList<>();
    private Tab tab = Tab.CLIENT;
    private int scroll;
    private int contentHeight;
    private int listX;
    private int listTop;
    private int listBottom;
    private int innerWidth;
    private int tabsY;
    private int clientTabX;
    private int serverTabX;
    private SliderSetting dragging;
    private ChoicePicker picker;
    private ThemeDefinition pickerPanel;
    private boolean closed;

    public SettingsScreen(Screen parent, TalkboxClientController controller, ScreenServices services) {
        super(TITLE);
        this.parent = parent;
        this.controller = controller;
        this.model = new SettingsModel(SettingsCatalog.standard(controller.content().themeIds()), controller.preferences());
        this.preview = new SettingsPreview(services.metrics());
        this.drawListRenderer = new DrawListRenderer(services.styles(), services.metrics());
    }

    private ThemeDefinition theme() {
        return controller.content().previewTheme(model.draft().effectiveTheme(), controller.serverSettings().defaultTheme(), null);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor source) {
        int mouseX = source.mouseX();
        int mouseY = source.mouseY();
        float partialTick = source.partialTicks();
        super.extractRenderState(source);
        TbGraphics graphics = new TbGraphics(source);
        ThemeDefinition theme = picking() ? pickerPanel : theme();
        Insets padding = theme.padding();
        int hintSpace = ControllerHintBar.visible() ? font.lineHeight + ControllerHintBar.MARGIN * 2 : 0;
        int panelWidth = Math.min(MAX_PANEL_WIDTH, width - MARGIN * 2);
        int panelHeight = height - MARGIN * 2 - hintSpace;
        int panelX = (width - panelWidth) / 2;
        int panelY = MARGIN;
        themeRenderer.box(graphics, theme, panelX, panelY, panelWidth, panelHeight, 1f);
        listX = panelX + padding.left();
        innerWidth = panelWidth - padding.horizontal();
        int y = panelY + padding.top();
        graphics.text(font, TITLE, listX, y, theme.nameColor());
        tabsY = y;
        serverTabX = listX + innerWidth - font.width(TAB_SERVER);
        clientTabX = serverTabX - TAB_GAP - font.width(TAB_CLIENT);
        graphics.text(font, TAB_CLIENT, clientTabX, tabsY, tabColor(theme, Tab.CLIENT, mouseX, mouseY));
        graphics.text(font, TAB_SERVER, serverTabX, tabsY, tabColor(theme, Tab.SERVER, mouseX, mouseY));
        int underlineX = tab == Tab.CLIENT ? clientTabX : serverTabX;
        int underlineWidth = font.width(tab == Tab.CLIENT ? TAB_CLIENT : TAB_SERVER);
        graphics.fill(underlineX, tabsY + font.lineHeight, underlineX + underlineWidth, tabsY + font.lineHeight + 1, theme.nameColor());
        y += font.lineHeight + GAP;
        int buttonsY = panelY + panelHeight - padding.bottom() - TalkboxButton.HEIGHT;
        layoutButtons(buttonsY);
        if (tab == Tab.CLIENT) {
            renderClient(graphics, theme, y, buttonsY, mouseX, mouseY);
        } else {
            renderServer(graphics, theme, y, buttonsY);
        }
        doneButton.render(graphics, font, DONE, mouseX, mouseY, 1f);
        cancelButton.render(graphics, font, CANCEL, mouseX, mouseY, 1f);
        resetButton.render(graphics, font, RESET_ALL, mouseX, mouseY, 1f);
        ControllerHintBar.render(graphics, font, controlContext(), width, height);
    }

    private void layoutButtons(int buttonsY) {
        int doneWidth = TalkboxButton.widthFor(font, DONE);
        int cancelWidth = TalkboxButton.widthFor(font, CANCEL);
        int resetWidth = TalkboxButton.widthFor(font, RESET_ALL);
        doneButton.place(listX + innerWidth - doneWidth, buttonsY, doneWidth);
        cancelButton.place(listX + innerWidth - doneWidth - GAP - cancelWidth, buttonsY, cancelWidth);
        resetButton.place(listX, buttonsY, resetWidth);
        boolean client = tab == Tab.CLIENT;
        cancelButton.setVisible(client);
        resetButton.setVisible(client);
        cancelButton.setEnabled(model.dirty());
    }

    private void renderClient(TbGraphics graphics, ThemeDefinition theme, int top, int buttonsY, int mouseX, int mouseY) {
        String sample = Component.translatableWithFallback(SettingsPreview.SAMPLE_KEY, SettingsPreview.SAMPLE).getString();
        ThemeDefinition shown = picking() ? theme() : theme;
        int inset = picking() ? PICKER_PADDING : Math.round(theme.contentPadding(PREVIEW_PADDING));
        int room = picking() ? shown.dialoguePadding(innerWidth).right() - shown.padding().right() : 0;
        int textWidth = innerWidth - inset * 2 - room;
        preview.fill(previewList, sample, model.draft(), controller.serverSettings(), shown, textWidth, Util.getMillis());
        int previewHeight = Math.max(font.lineHeight * (picking() ? PICKER_LINES : 2), (int) Math.ceil(preview.textHeight())) + inset * 2;
        themeRenderer.box(graphics, shown, listX, top, innerWidth, previewHeight, (float) model.draft().effectiveBoxOpacity());
        if (picking()) {
            themeRenderer.decoration(graphics, shown, listX, top, innerWidth, previewHeight, (float) model.draft().effectiveBoxOpacity());
        }
        drawListRenderer.render(graphics, previewList, listX + inset, top + inset, 1f);
        int descriptionTop = buttonsY - GAP - font.lineHeight * DESCRIPTION_LINES;
        listTop = top + previewHeight + GAP;
        listBottom = descriptionTop - GAP;
        if (picking()) {
            listBottom = buttonsY - GAP;
            renderPicker(graphics, theme, mouseX, mouseY);
            return;
        }
        rebuild();
        if (picker != null) {
            picker = null;
            ensureSelectedVisible();
        }
        clampScroll();
        graphics.scissor(listX, listTop, listX + innerWidth, listBottom);
        for (Entry entry : entries) {
            int rowY = listTop + entry.y() - scroll;
            if (rowY + ROW_HEIGHT < listTop || rowY > listBottom) {
                continue;
            }
            if (entry.option() == null) {
                graphics.text(font, entry.header(), listX, rowY + 3, theme.nameColor());
                graphics.fill(listX, rowY + ROW_HEIGHT - 1, listX + innerWidth, rowY + ROW_HEIGHT, UiColors.RELATIONSHIP_RULE);
            } else {
                renderOption(graphics, theme, entry.option(), rowY, mouseX, mouseY);
            }
        }
        graphics.endScissor();
        renderDescription(graphics, theme, descriptionTop);
    }

    private boolean picking() {
        return picker != null && picker.isOpen();
    }

    private int pickerRows() {
        return Math.max(1, (listBottom - listTop) / ROW_HEIGHT);
    }

    private int pickerAt(double mouseX, double mouseY) {
        if (!insideList(mouseX, mouseY)) {
            return -1;
        }
        int column = Math.min(picker.columns() - 1, (int) ((mouseX - listX) * picker.columns() / innerWidth));
        int row = (int) ((mouseY - listTop) / ROW_HEIGHT);
        int index = (picker.topRow() + row) * picker.columns() + column;
        return row < pickerRows() && index < picker.size() ? index : -1;
    }

    private void openPicker(SettingOption option) {
        pickerPanel = theme();
        picker = ChoicePicker.open(model, option, PICKER_COLUMNS);
        if (picker != null) {
            picker.showSelected(pickerRows());
        }
    }

    private void renderPicker(TbGraphics graphics, ThemeDefinition theme, int mouseX, int mouseY) {
        picker.scroll(0, pickerRows());
        int hovered = pickerAt(mouseX, mouseY);
        int columnWidth = innerWidth / picker.columns();
        graphics.scissor(listX, listTop, listX + innerWidth, listBottom);
        for (int row = 0; row < pickerRows(); row++) {
            for (int column = 0; column < picker.columns(); column++) {
                int index = (picker.topRow() + row) * picker.columns() + column;
                if (index >= picker.size()) {
                    break;
                }
                int x = listX + column * columnWidth;
                int y = listTop + row * ROW_HEIGHT;
                boolean selected = index == picker.selected();
                if (selected || index == hovered) {
                    graphics.fill(x, y, x + columnWidth - 2, y + ROW_HEIGHT, selected ? UiColors.ROW_SELECTED : UiColors.ROW_HOVER);
                }
                String label = font.plainSubstrByWidth(Labels.of(picker.label(index)).getString(), columnWidth - 6);
                graphics.text(font, label, x + 2, y + 3, selected ? theme.nameColor() : theme.textColor());
            }
        }
        graphics.endScissor();
        if (picker.rows() > pickerRows()) {
            int length = listBottom - listTop;
            int thumb = Math.max(ROW_HEIGHT, length * pickerRows() / picker.rows());
            int top = listTop + (length - thumb) * picker.topRow() / (picker.rows() - pickerRows());
            graphics.fill(listX + innerWidth - 1, top, listX + innerWidth, top + thumb, theme.nameColor());
        }
    }

    private void renderOption(TbGraphics graphics, ThemeDefinition theme, SettingOption option, int rowY, int mouseX, int mouseY) {
        boolean available = model.isAvailable(option);
        boolean selected = model.selected() == option;
        boolean hovered = insideList(mouseX, mouseY) && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
        if (selected) {
            graphics.fill(listX, rowY, controlX() - 2, rowY + ROW_HEIGHT, UiColors.ROW_SELECTED);
        } else if (hovered) {
            graphics.fill(listX, rowY, controlX() - 2, rowY + ROW_HEIGHT, UiColors.ROW_HOVER);
        }
        int labelColor = available ? theme.textColor() : theme.choiceColors().dimmed();
        graphics.text(font, Labels.of(option.label()), listX + 2, rowY + 3, labelColor);
        int controlX = controlX();
        int valueColor = !available ? theme.choiceColors().dimmed()
                : option.isDefault(model.draft()) ? theme.textColor() : theme.nameColor();
        Component value = Labels.of(option.value(model.draft()));
        if (option.kind() == SettingOption.Kind.SLIDER) {
            SliderSetting slider = (SliderSetting) option;
            int trackRight = controlX + CONTROL_WIDTH - VALUE_WIDTH - GAP;
            int trackY = rowY + (ROW_HEIGHT - TRACK_HEIGHT) / 2;
            graphics.fill(controlX, trackY, trackRight, trackY + TRACK_HEIGHT, UiColors.RELATIONSHIP_TRACK);
            int knobX = controlX + (int) Math.round(slider.fraction(model.draft()) * (trackRight - controlX));
            graphics.fill(knobX - KNOB_HALF_WIDTH, rowY + 2, knobX + KNOB_HALF_WIDTH, rowY + ROW_HEIGHT - 2,
                    available ? theme.nameColor() : theme.choiceColors().dimmed());
            int valueX = controlX + CONTROL_WIDTH - font.width(value);
            graphics.text(font, value, valueX, rowY + 3, valueColor);
            return;
        }
        boolean overControl = hovered && mouseX >= controlX;
        graphics.fill(controlX, rowY + 1, controlX + CONTROL_WIDTH, rowY + ROW_HEIGHT - 1,
                !available ? UiColors.BUTTON_DISABLED : overControl ? UiColors.BUTTON_HOVER : UiColors.BUTTON_FILL);
        Component shown = ChoicePicker.canPick(option) ? Component.empty().append(value).append(CHOICE_LIST)
                : option.kind() == SettingOption.Kind.CHOICE
                ? Component.empty().append(CHOICE_LEFT).append(value).append(CHOICE_RIGHT) : value;
        String clipped = font.plainSubstrByWidth(shown.getString(), CONTROL_WIDTH - 4);
        int textX = controlX + (CONTROL_WIDTH - font.width(clipped)) / 2;
        graphics.text(font, clipped, textX, rowY + 3, valueColor);
    }

    private void renderDescription(TbGraphics graphics, ThemeDefinition theme, int top) {
        SettingOption option = model.selected();
        List<FormattedCharSequence> lines = new ArrayList<>();
        option.note(model.draft(), controller.serverSettings())
                .ifPresent(note -> lines.addAll(font.split(Labels.of(note), innerWidth)));
        int noteLines = lines.size();
        lines.addAll(font.split(Labels.of(option.description()), innerWidth));
        for (int i = 0; i < Math.min(DESCRIPTION_LINES, lines.size()); i++) {
            int color = i < noteLines ? theme.choiceColors().locked() : UiColors.SCREEN_MUTED;
            graphics.text(font, lines.get(i), listX, top + i * font.lineHeight, color);
        }
    }

    private void renderServer(TbGraphics graphics, ThemeDefinition theme, int top, int buttonsY) {
        boolean connected = minecraft != null && minecraft.level != null;
        List<ServerSettingsView.Row> rows = ServerSettingsView.rows(connected, controller.handshakeStatus(),
                controller.serverModVersion(), controller.serverSettings());
        int y = top;
        if (rows.isEmpty()) {
            for (FormattedCharSequence line : font.split(Labels.of(ServerSettingsView.NOT_CONNECTED), innerWidth)) {
                graphics.text(font, line, listX, y, theme.textColor());
                y += font.lineHeight;
            }
            return;
        }
        for (ServerSettingsView.Row row : rows) {
            graphics.text(font, Labels.of(row.label()), listX + 2, y + 3, theme.textColor());
            Component value = Labels.of(row.value());
            graphics.text(font, value, listX + innerWidth - font.width(value) - 2, y + 3, theme.nameColor());
            y += ROW_HEIGHT;
        }
        y += GAP;
        for (FormattedCharSequence line : font.split(Labels.of(ServerSettingsView.READ_ONLY), innerWidth)) {
            if (y + font.lineHeight > buttonsY - GAP) {
                break;
            }
            graphics.text(font, line, listX, y, UiColors.SCREEN_MUTED);
            y += font.lineHeight;
        }
    }

    private void rebuild() {
        entries.clear();
        int y = 0;
        for (SettingsModel.Section section : model.sections()) {
            entries.add(new Entry(null, Labels.of(section.category().label()), y));
            y += ROW_HEIGHT;
            for (SettingOption option : section.options()) {
                entries.add(new Entry(option, null, y));
                y += ROW_HEIGHT;
            }
            y += GAP;
        }
        contentHeight = y;
    }

    private void clampScroll() {
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - (listBottom - listTop))));
    }

    private void ensureSelectedVisible() {
        for (Entry entry : entries) {
            if (entry.option() == model.selected()) {
                int visible = listBottom - listTop;
                int headerSlack = entry.y() >= ROW_HEIGHT ? ROW_HEIGHT : 0;
                if (entry.y() - headerSlack < scroll) {
                    scroll = entry.y() - headerSlack;
                } else if (entry.y() + ROW_HEIGHT > scroll + visible) {
                    scroll = entry.y() + ROW_HEIGHT - visible;
                }
                clampScroll();
                return;
            }
        }
    }

    private int controlX() {
        return listX + innerWidth - CONTROL_WIDTH - 2;
    }

    private boolean insideList(double mouseX, double mouseY) {
        return mouseX >= listX && mouseX < listX + innerWidth && mouseY >= listTop && mouseY < listBottom;
    }

    private Entry entryAt(double mouseX, double mouseY) {
        if (!insideList(mouseX, mouseY)) {
            return null;
        }
        for (Entry entry : entries) {
            int rowY = listTop + entry.y() - scroll;
            if (entry.option() != null && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
                return entry;
            }
        }
        return null;
    }

    private int tabColor(ThemeDefinition theme, Tab which, double mouseX, double mouseY) {
        if (tab == which) {
            return theme.nameColor();
        }
        return overTab(which, mouseX, mouseY) ? theme.choiceColors().hover() : theme.choiceColors().dimmed();
    }

    private boolean overTab(Tab which, double mouseX, double mouseY) {
        int x = which == Tab.CLIENT ? clientTabX : serverTabX;
        int w = font.width(which == Tab.CLIENT ? TAB_CLIENT : TAB_SERVER);
        return mouseY >= tabsY && mouseY < tabsY + font.lineHeight + 1 && mouseX >= x && mouseX < x + w;
    }

    private void switchTab(Tab next) {
        if (tab != next) {
            tab = next;
            dragging = null;
            picker = null;
        }
    }

    private boolean click(double mouseX, double mouseY, int button) {
        for (Tab which : Tab.values()) {
            if (overTab(which, mouseX, mouseY)) {
                switchTab(which);
                return true;
            }
        }
        if (doneButton.clicked(mouseX, mouseY)) {
            onClose();
            return true;
        }
        if (cancelButton.clicked(mouseX, mouseY)) {
            cancel();
            return true;
        }
        if (resetButton.clicked(mouseX, mouseY)) {
            picker = null;
            model.resetAll();
            return true;
        }
        if (tab != Tab.CLIENT) {
            return false;
        }
        if (picking()) {
            int index = pickerAt(mouseX, mouseY);
            if (index >= 0) {
                boolean again = index == picker.selected();
                picker.select(index);
                if (again) {
                    picker.close();
                }
            } else if (!insideList(mouseX, mouseY)) {
                picker.close();
            }
            return true;
        }
        Entry entry = entryAt(mouseX, mouseY);
        if (entry == null) {
            return false;
        }
        SettingOption option = entry.option();
        model.select(model.indexOf(option));
        if (mouseX < controlX() || !model.isAvailable(option)) {
            return true;
        }
        if (option instanceof SliderSetting slider) {
            dragging = slider;
            drag(mouseX);
        } else if (ChoicePicker.canPick(option)) {
            openPicker(option);
        } else if (option.kind() == SettingOption.Kind.CHOICE) {
            model.adjust(option, button == TalkboxKeys.MOUSE_PRIMARY ? 1 : -1);
        } else {
            model.activate(option);
        }
        return true;
    }

    private void drag(double mouseX) {
        if (dragging == null) {
            return;
        }
        int trackLeft = controlX();
        int trackRight = trackLeft + CONTROL_WIDTH - VALUE_WIDTH - GAP;
        model.setFraction(dragging, (mouseX - trackLeft) / Math.max(1.0, trackRight - trackLeft));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (click(event.x(), event.y(), event.button())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging != null) {
            drag(event.x());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (picking()) {
            picker.scroll(-(int) Math.signum(scrollY), pickerRows());
            return true;
        }
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY) * SCROLL_STEP);
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (TalkboxKeys.isEscape(keyCode)) {
            if (picking()) {
                picker.cancel();
                return true;
            }
            onClose();
            return true;
        }
        if (TalkboxKeys.isTab(keyCode)) {
            switchTab(tab == Tab.CLIENT ? Tab.SERVER : Tab.CLIENT);
            return true;
        }
        if (tab != Tab.CLIENT) {
            return super.keyPressed(event);
        }
        ControllerAction action = TalkboxKeys.isUp(keyCode) ? ControllerAction.UP
                : TalkboxKeys.isDown(keyCode) ? ControllerAction.DOWN
                : TalkboxKeys.isLeft(keyCode) ? ControllerAction.LEFT
                : TalkboxKeys.isRight(keyCode) ? ControllerAction.RIGHT
                : TalkboxKeys.isScreenAdvance(keyCode) ? ControllerAction.ADVANCE
                : TalkboxKeys.isReset(keyCode) ? ControllerAction.SECONDARY : null;
        if (action == null) {
            return super.keyPressed(event);
        }
        control(action);
        return true;
    }

    @Override
    public ControlContext controlContext() {
        return ControlContext.SETTINGS;
    }

    @Override
    public void onControl(ControllerAction action, boolean pressed) {
        if (!pressed) {
            return;
        }
        if (picking() && tab == Tab.CLIENT) {
            picker.control(action, pickerRows());
            return;
        }
        switch (action) {
            case BACK -> onClose();
            case TAB_PREVIOUS -> switchTab(Tab.CLIENT);
            case TAB_NEXT -> switchTab(Tab.SERVER);
            default -> {
                if (tab == Tab.CLIENT) {
                    control(action);
                }
            }
        }
    }

    private void control(ControllerAction action) {
        if (picking()) {
            picker.control(action, pickerRows());
        } else if (action == ControllerAction.ADVANCE && ChoicePicker.canPick(model.selected())) {
            openPicker(model.selected());
        } else {
            model.control(action);
            ensureSelectedVisible();
        }
    }

    @Override
    public void onClose() {
        if (closed) {
            return;
        }
        closed = true;
        if (model.dirty()) {
            controller.updatePreferences(model.commit());
        }
        returnToParent();
    }

    private void cancel() {
        if (closed) {
            return;
        }
        closed = true;
        model.revert();
        returnToParent();
    }

    private void returnToParent() {
        McScreens.open(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
