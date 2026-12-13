package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.input.TalkboxKeys;
import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.TbGraphics;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.editor.LinePreview;
import com.craisinlord.talkbox.core.client.editor.QuickFixLayout;
import com.craisinlord.talkbox.core.client.editor.QuickFixModel;
import com.craisinlord.talkbox.core.client.editor.QuickFixTool;
import com.craisinlord.talkbox.core.net.message.EditorSave;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

public final class QuickFixScreen extends Screen implements EditorPanel {
    private static final int PANEL_PADDING = 6;
    private static final int PREVIEW_PADDING = 6;
    private static final int PANEL_COLOR = 0xF0101018;
    private static final int BUTTON_PADDING = 10;

    private final TalkboxClientController controller;
    private final ClientPlatform platform;
    private final QuickFixModel model;
    private final ScreenServices services;
    private final LinePreview preview;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final DrawListRenderer drawListRenderer;
    private final DrawList drawList = new DrawList();
    private QuickFixLayout layout;
    private MultiLineEditBox box;
    private Button fieldButton;
    private Button placeButton;
    private Button undoButton;
    private Button redoButton;
    private Button saveButton;
    private int revision = -1;
    private boolean closing;
    private boolean refocus;
    private boolean keptOpen;

    public QuickFixScreen(TalkboxClientController controller, ClientPlatform platform, QuickFixModel model, ScreenServices services) {
        super(QuickFixText.TITLE);
        this.controller = controller;
        this.platform = platform;
        this.model = model;
        this.services = services;
        this.preview = new LinePreview(controller, services.metrics(), platform::playerName, platform::translate);
        this.drawListRenderer = new DrawListRenderer(services.styles(), services.metrics());
    }

    @Override
    protected void init() {
        keptOpen = false;
        boolean fields = model.fieldCount() > 1;
        boolean places = model.opened().fields().stream().anyMatch(field -> field.places().size() > 1);
        layout = QuickFixLayout.of(width, height, font.lineHeight, fields || places);
        int half = (layout.width() - QuickFixLayout.GAP) / 2;
        fieldButton = button(QuickFixText.fieldButton(model), layout.left(), layout.selectorsY(), half, () -> model.moveField(1));
        placeButton = button(QuickFixText.placeButton(model), layout.left() + half + QuickFixLayout.GAP, layout.selectorsY(), half, model::nextPlace);
        fieldButton.setVisible(fields);
        box = MultiLineEditBox.builder().setX(layout.left()).setY(layout.editY()).setPlaceholder(QuickFixText.EDIT)
                .build(font, layout.width(), layout.editHeight(), QuickFixText.EDIT);
        box.setCharacterLimit(EditorSave.MAX_TEXT_CHARS);
        box.setValue(model.text());
        box.setValueListener(text -> {
            closing = false;
            model.type(text, Util.getMillis());
        });
        addRenderableWidget(box);
        if (layout.tools()) {
            int x = layout.left();
            for (QuickFixTool tool : QuickFixTool.values()) {
                int wide = font.width(QuickFixText.tool(tool)) + BUTTON_PADDING;
                button(QuickFixText.tool(tool), x, layout.toolsY(), wide, () -> insert(tool));
                x += wide + QuickFixLayout.GAP / 2;
            }
        }
        int x = layout.left();
        undoButton = button(QuickFixText.UNDO, x, layout.buttonsY(), wide(QuickFixText.UNDO), () -> model.undo(Util.getMillis()));
        x += undoButton.getWidth() + QuickFixLayout.GAP;
        redoButton = button(QuickFixText.REDO, x, layout.buttonsY(), wide(QuickFixText.REDO), () -> model.redo(Util.getMillis()));
        x += redoButton.getWidth() + QuickFixLayout.GAP;
        x += button(QuickFixText.REPLAY, x, layout.buttonsY(), wide(QuickFixText.REPLAY), preview::replay).getWidth() + QuickFixLayout.GAP;
        int saveWidth = Math.max(wide(QuickFixText.primary(QuickFixModel.Action.SAVE_ANYWAY)), wide(QuickFixText.primary(QuickFixModel.Action.TAKE_OVER)));
        saveButton = button(QuickFixText.primary(model.primary()), layout.right() - saveWidth, layout.buttonsY(), saveWidth,
                () -> model.runPrimary(Util.getMillis()));
        int closeWidth = wide(QuickFixText.CLOSE);
        int pageWidth = wide(QuickFixText.PAGE);
        if (minecraft != null && minecraft.hasSingleplayerServer()
                && x + pageWidth + QuickFixLayout.GAP <= layout.right() - saveWidth - QuickFixLayout.GAP - closeWidth) {
            button(QuickFixText.PAGE, x, layout.buttonsY(), pageWidth, model::openPage);
        }
        button(QuickFixText.CLOSE, layout.right() - saveWidth - QuickFixLayout.GAP - closeWidth, layout.buttonsY(), closeWidth, this::onClose);
        setInitialFocus(box);
        revision = -1;
        sync();
    }

    void keepOpen() {
        keptOpen = true;
    }

    void abandon() {
        controller.abandonEditor(model);
    }

    private int wide(Component label) {
        return font.width(label) + BUTTON_PADDING;
    }

    private Button button(Component label, int x, int y, int wide, Runnable action) {
        return addRenderableWidget(Button.builder(label, pressed -> action.run()).bounds(x, y, wide, QuickFixLayout.BUTTON_HEIGHT).build());
    }

    private void insert(QuickFixTool tool) {
        if (!model.editable()) {
            return;
        }
        setFocused(box);
        QuickFixTags.insert(box, tool);
        refocus = true;
    }

    private void sync() {
        if (revision != model.revision()) {
            revision = model.revision();
            if (!box.getValue().equals(model.text())) {
                box.setValue(model.text());
            }
        }
        box.active = model.editable();
        fieldButton.setMessage(QuickFixText.fieldButton(model));
        placeButton.setMessage(QuickFixText.placeButton(model));
        placeButton.setVisible(model.field().map(field -> field.places().size() > 1).orElse(false));
        undoButton.active = model.canUndo();
        redoButton.active = model.canRedo();
        saveButton.active = model.primary() != QuickFixModel.Action.NONE;
        saveButton.setMessage(QuickFixText.primary(model.primary()));
    }

    @Override
    public void tick() {
        if (refocus) {
            refocus = false;
            setFocused(box);
        }
        sync();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor source) {
        TbGraphics graphics = new TbGraphics(source);
        graphics.fill(layout.left() - PANEL_PADDING, layout.top() - PANEL_PADDING, layout.right() + PANEL_PADDING,
                layout.buttonsY() + QuickFixLayout.BUTTON_HEIGHT + PANEL_PADDING, PANEL_COLOR);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor target) {
        int mouseX = target.mouseX();
        int mouseY = target.mouseY();
        float partialTick = target.partialTicks();
        super.extractRenderState(target);
        TbGraphics graphics = new TbGraphics(target);
        int sourceWidth = Math.min(font.width(QuickFixText.source(model)), layout.width() / 2);
        String header = font.plainSubstrByWidth(QuickFixText.header(model).getString(), layout.width() - sourceWidth - QuickFixLayout.GAP);
        graphics.text(font, header, layout.left(), layout.top(), UiColors.SCREEN_TEXT);
        String source = font.plainSubstrByWidth(QuickFixText.source(model).getString(), sourceWidth);
        graphics.text(font, source, layout.right() - font.width(source), layout.top(), UiColors.SCREEN_MUTED);
        renderPreview(graphics);
        int line = 0;
        for (QuickFixText.Line status : QuickFixText.status(model, platform, closing)) {
            for (FormattedCharSequence part : font.split(status.text(), layout.width())) {
                if (line < layout.statusLines()) {
                    graphics.text(font, part, layout.left(), layout.statusY() + line++ * font.lineHeight,
                            status.error() ? UiColors.RESULT_FAILURE : UiColors.SCREEN_MUTED);
                }
            }
        }
    }

    private void renderPreview(TbGraphics graphics) {
        TbId speaker = preview.show(model.field());
        ThemeDefinition theme = preview.theme(speaker);
        themeRenderer.box(graphics, theme, layout.left(), layout.previewY(), layout.width(), layout.previewHeight(),
                (float) controller.preferences().effectiveBoxOpacity());
        int inset = Math.round(theme.contentPadding(PREVIEW_PADDING));
        preview.fill(drawList, model.text(), speaker, layout.width() - inset * 2, Util.getMillis());
        graphics.scissor(layout.left(), layout.previewY(), layout.right(), layout.previewY() + layout.previewHeight());
        String name = preview.name(speaker);
        int y = layout.previewY() + inset;
        graphics.text(font, name, layout.left() + inset, y, preview.nameColor(speaker));
        drawListRenderer.render(graphics, drawList, layout.left() + inset, y + font.lineHeight + 2, 1f);
        graphics.endScissor();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (event.hasControlDown() && !event.hasAltDown()) {
            if (keyCode == InputConstants.KEY_S) {
                model.runPrimary(Util.getMillis());
                return true;
            }
            if (keyCode == InputConstants.KEY_Y || keyCode == InputConstants.KEY_Z && event.hasShiftDown()) {
                model.redo(Util.getMillis());
                sync();
                return true;
            }
            if (keyCode == InputConstants.KEY_Z) {
                model.undo(Util.getMillis());
                sync();
                return true;
            }
        }
        if (TalkboxKeys.isEscape(keyCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        if (model.dirty() && !closing) {
            closing = true;
            return;
        }
        controller.closeEditor();
    }

    @Override
    public void removed() {
        if (!keptOpen) {
            abandon();
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return services.pauseRequested().getAsBoolean();
    }
}
