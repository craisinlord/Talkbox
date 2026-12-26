package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.input.ControllerScreen;
import com.craisinlord.talkbox.client.input.TalkboxKeys;
import com.craisinlord.talkbox.client.platform.McScreens;
import com.craisinlord.talkbox.client.render.BoxTransition;
import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.TbGraphics;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.core.client.input.ControllerControls;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.layout.IndicatorPlacement;
import com.craisinlord.talkbox.core.present.layout.PanelAnchor;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Util;
import net.minecraft.network.chat.Component;

public final class ConversationScreen extends Screen implements ControllerScreen {
    private static final Component TITLE = Component.translatableWithFallback("talkbox.screen.conversation",
            "Conversation");

    private final ConversationView view;
    private final ConversationIntents intents;
    private final ScreenServices services;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final DrawListRenderer drawListRenderer;
    private final ChoiceListRenderer choiceList;
    private final PortraitRenderer portraitRenderer = new PortraitRenderer(themeRenderer);
    private final BacklogOverlay backlog = new BacklogOverlay(themeRenderer);
    private final ConversationLayout layout = new ConversationLayout();
    private final BoxTransition transition = new BoxTransition();
    private final DrawList drawList = new DrawList();
    private final ConversationInputPanel inputPanel;
    private final HandInPanel handInPanel = new HandInPanel();
    private final TalkboxButton pencil = new TalkboxButton();
    private boolean fastForwardHeld;
    private int heldAnswerKey;

    public ConversationScreen(ConversationView view, ConversationIntents intents, ScreenServices services) {
        super(TITLE);
        this.view = view;
        this.intents = intents;
        this.services = services;
        this.drawListRenderer = new DrawListRenderer(services.styles(), services.metrics());
        this.choiceList = new ChoiceListRenderer(themeRenderer, drawListRenderer);
        this.inputPanel = new ConversationInputPanel(intents);
    }

    @Override
    protected void init() {
        inputPanel.attach(this::addRenderableWidget, font, width);
    }

    @Override
    public void tick() {
        if (!view.hidesHud()) {
            McScreens.open(null);
            return;
        }
        services.hud().setHidden(view.hidesHud());
        inputPanel.sync(view.mode() == ConversationMode.INPUT, view.inputMaxLength(), this);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor source) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor source) {
        int mouseX = source.mouseX();
        int mouseY = source.mouseY();
        float partialTick = source.partialTicks();
        if (view.cinematicActive()) {
            return;
        }
        TbGraphics graphics = new TbGraphics(source);
        long now = Util.getMillis();
        ThemeDefinition theme = view.theme();
        PortraitSpec portrait = view.portrait();
        layout.compute(width, height, theme, portrait.visible(), font.lineHeight, view::textHeight);
        transition.update(view.transition(), view.phase(), view.transitionProgress(), view.accessibility());
        float alpha = transition.alpha() * clampOpacity(view.boxOpacityScale());
        graphics.push();
        transition.apply(graphics, layout.centerX(), layout.centerY());
        if (layout.portraitVisible()) {
            portraitRenderer.render(graphics, theme, portrait, layout.portraitX(), layout.portraitY(),
                    ConversationLayout.PORTRAIT_SIZE, mouseX, mouseY, alpha);
        }
        themeRenderer.box(graphics, theme, layout.boxX(), layout.boxY(), layout.boxWidth(), layout.boxHeight(), alpha);
        themeRenderer.decoration(graphics, theme, layout.boxX(), layout.boxY(), layout.boxWidth(), layout.boxHeight(), alpha);
        drawNamePlate(graphics, theme, alpha);
        view.fillText(drawList, layout.textWidth(), now);
        drawListRenderer.render(graphics, drawList, layout.textX(), layout.textY(), 1f);
        if (view.continueVisible() && view.mode() == ConversationMode.LINES) {
            float ix = IndicatorPlacement.left(layout.contentRight(),
                    layout.contentRight() - theme.padding().right() / 2f - ThemeRenderer.INDICATOR_SIZE / 2f - 2f,
                    theme.box().slices().right(), ThemeRenderer.INDICATOR_SIZE);
            float iy = IndicatorPlacement.top(layout.boxBottom(),
                    layout.boxBottom() - theme.padding().bottom() / 2f - ThemeRenderer.INDICATOR_SIZE / 2f - 2f,
                    theme.box().bottomFrame(), ThemeRenderer.INDICATOR_SIZE);
            themeRenderer.continueIndicator(graphics, theme, ix, iy, now, view.accessibility(), transition.alpha());
        }
        drawModeContent(graphics, theme, mouseX, mouseY, transition.alpha());
        graphics.pop();
        drawPencil(graphics, mouseX, mouseY, transition.alpha());
        inputPanel.position(layout, theme);
        super.extractRenderState(source);
        if (backlog.sync(view.backlogOpen())) {
            graphics.nextLayer();
            backlog.render(graphics, font, theme, view.backlog(), width, height);
        }
        ControllerHintBar.render(graphics, font, controlContext(), width, height);
    }

    private void drawPencil(TbGraphics graphics, int mouseX, int mouseY, float alpha) {
        pencil.setVisible(intents.canEdit() && !view.backlogOpen());
        int size = TalkboxButton.widthFor(font, QuickFixText.PENCIL);
        pencil.place(layout.boxRight() - size, layout.boxY(), size);
        pencil.render(graphics, font, QuickFixText.PENCIL, mouseX, mouseY, alpha);
        if (pencil.contains(mouseX, mouseY)) {
            graphics.tooltip(font, QuickFixText.PENCIL_HINT, mouseX, mouseY);
        }
    }

    @Override
    public ControlContext controlContext() {
        if (view.cinematicActive()) {
            return ControlContext.DIALOGUE_HIDDEN;
        }
        if (view.backlogOpen()) {
            return ControlContext.DIALOGUE_BACKLOG;
        }
        return switch (view.mode()) {
            case CHOICES -> ControlContext.DIALOGUE_CHOICES;
            case INPUT -> ControlContext.DIALOGUE_INPUT;
            case HAND_IN -> view.handIn().isPresent() ? ControlContext.DIALOGUE_HAND_IN : ControlContext.DIALOGUE_LINES;
            default -> ControlContext.DIALOGUE_LINES;
        };
    }

    @Override
    public void onControl(ControllerAction action, boolean pressed) {
        switch (ControllerControls.route(controlContext(), action, pressed)) {
            case ADVANCE -> intents.advance();
            case FAST_FORWARD_START -> setFastForward(true);
            case FAST_FORWARD_STOP -> setFastForward(false);
            case SELECT_PREVIOUS -> moveChoice(-1);
            case SELECT_NEXT -> moveChoice(1);
            case CHOOSE_SELECTED -> chooseSelected();
            case OFFER_HAND_IN -> offerHandIn();
            case CANCEL_HAND_IN -> intents.offerHandIn(0);
            case TOGGLE_BACKLOG -> intents.toggleBacklog();
            case SCROLL_BACKLOG_UP -> backlog.scroll(1, font);
            case SCROLL_BACKLOG_DOWN -> backlog.scroll(-1, font);
            case CLOSE -> intents.close();
            case SKIP_HOLD_START, SKIP_HOLD_STOP, NONE -> {
            }
        }
    }

    private void moveChoice(int delta) {
        if (!view.choices().isEmpty()) {
            intents.moveChoice(delta);
        }
    }

    private void chooseSelected() {
        int selected = view.selectedChoice();
        if (selected >= 0 && selected < view.choices().size()) {
            intents.choose(selected);
        }
    }

    private void drawNamePlate(TbGraphics graphics, ThemeDefinition theme, float alpha) {
        String name = view.speakerName();
        if (name == null || name.isEmpty()) {
            return;
        }
        int y = layout.namePlateY(ThemeRenderer.NAME_PLATE_HEIGHT);
        themeRenderer.namePlate(graphics, theme, font, name, view.speakerNameColor(), layout.namePlateX(), y, alpha);
    }

    private PanelAnchor panelAnchor(ThemeDefinition theme) {
        String name = view.speakerName();
        if (name == null || name.isEmpty()) {
            return PanelAnchor.withoutPlate(layout.boxRight(), layout.boxY(), ConversationLayout.GAP);
        }
        return new PanelAnchor(layout.boxRight(), layout.boxY(), layout.namePlateX() + themeRenderer.namePlateWidth(theme, font, name),
                layout.namePlateY(ThemeRenderer.NAME_PLATE_HEIGHT), ConversationLayout.GAP);
    }

    private void drawModeContent(TbGraphics graphics, ThemeDefinition theme, int mouseX, int mouseY, float alpha) {
        ConversationMode mode = view.mode();
        if (mode != ConversationMode.CHOICES) {
            choiceList.hidden();
        }
        if (mode == ConversationMode.CHOICES) {
            List<ChoiceView> choices = view.choices();
            choiceList.layout(font, theme, view, panelAnchor(theme), layout.boxWidth());
            choiceList.render(graphics, font, theme, view, alpha);
            int hovered = choiceList.hitTest(mouseX, mouseY);
            if (hovered != TalkboxScreenConstants.NONE && choices.get(hovered).hasLockedReason()) {
                graphics.tooltip(font, Component.literal(choices.get(hovered).lockedReason()), mouseX, mouseY);
            }
        } else if (mode == ConversationMode.HAND_IN) {
            view.handIn().ifPresent(handIn -> {
                handInPanel.layout(font, theme, handIn, panelAnchor(theme), layout.boxWidth());
                handInPanel.render(graphics, font, theme, themeRenderer, handIn, mouseX, mouseY, alpha);
            });
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (TalkboxKeys.isEscape(keyCode)) {
            if (!view.backlogOpen() && view.mode() == ConversationMode.HAND_IN && view.handIn().isPresent()) {
                intents.offerHandIn(0);
                return true;
            }
            if (view.backlogOpen()) {
                intents.toggleBacklog();
            } else {
                intents.close();
            }
            return true;
        }
        boolean repeated = repeatsAnswer(event);
        if (view.cinematicActive()) {
            return handleAdvanceKey(event);
        }
        if (view.backlogOpen()) {
            if (services.keys().backlog().matches(event)) {
                intents.toggleBacklog();
            } else if (TalkboxKeys.isPageUp(keyCode) || TalkboxKeys.isUp(keyCode)) {
                backlog.scroll(1, font);
            } else if (TalkboxKeys.isPageDown(keyCode) || TalkboxKeys.isDown(keyCode)) {
                backlog.scroll(-1, font);
            }
            return true;
        }
        ConversationMode mode = view.mode();
        if (mode == ConversationMode.INPUT) {
            if (TalkboxKeys.isConfirm(keyCode)) {
                if (!repeated) {
                    inputPanel.submit();
                }
                return true;
            }
            return super.keyPressed(event);
        }
        if (intents.canEdit() && services.keys().edit().matches(event)) {
            intents.edit();
            return true;
        }
        if (services.keys().backlog().matches(event)) {
            intents.toggleBacklog();
            return true;
        }
        if (mode == ConversationMode.CHOICES) {
            return repeated || handleChoiceKey(event);
        }
        if (mode == ConversationMode.HAND_IN && view.handIn().isPresent()
                && (TalkboxKeys.isScreenAdvance(keyCode) || services.keys().advance().matches(event))) {
            if (!repeated) {
                offerHandIn();
            }
            return true;
        }
        return handleAdvanceKey(event) || super.keyPressed(event);
    }

    private boolean repeatsAnswer(KeyEvent event) {
        int keyCode = event.key();
        if (!TalkboxKeys.isScreenAdvance(keyCode) && TalkboxKeys.choiceIndex(keyCode) == TalkboxKeys.NO_CHOICE
                && !services.keys().advance().matches(event)) {
            return false;
        }
        boolean repeated = heldAnswerKey == keyCode;
        heldAnswerKey = keyCode;
        return repeated;
    }

    private boolean handleAdvanceKey(KeyEvent event) {
        if (!TalkboxKeys.isScreenAdvance(event.key()) && !services.keys().advance().matches(event)) {
            return false;
        }
        if (!fastForwardHeld) {
            intents.advance();
        }
        setFastForward(true);
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        int keyCode = event.key();
        if (keyCode == heldAnswerKey) {
            heldAnswerKey = 0;
        }
        if (TalkboxKeys.isScreenAdvance(keyCode) || services.keys().advance().matches(event)) {
            setFastForward(false);
        }
        return super.keyReleased(event);
    }

    private boolean handleChoiceKey(KeyEvent event) {
        int keyCode = event.key();
        int count = view.choices().size();
        if (count == 0) {
            return false;
        }
        int direct = TalkboxKeys.choiceIndex(keyCode);
        if (direct != TalkboxKeys.NO_CHOICE) {
            if (direct < count) {
                intents.choose(direct);
            }
            return true;
        }
        int selected = view.selectedChoice();
        if (TalkboxKeys.isUp(keyCode)) {
            intents.moveChoice(-1);
            return true;
        }
        if (TalkboxKeys.isDown(keyCode)) {
            intents.moveChoice(1);
            return true;
        }
        if (TalkboxKeys.isScreenAdvance(keyCode) || services.keys().advance().matches(event)) {
            if (selected >= 0 && selected < count) {
                intents.choose(selected);
            }
            return true;
        }
        return false;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        if (!view.cinematicActive() && !view.backlogOpen() && view.mode() == ConversationMode.CHOICES) {
            selectHovered(mouseX, mouseY);
        }
        super.mouseMoved(mouseX, mouseY);
    }

    private void selectHovered(double mouseX, double mouseY) {
        int hovered = choiceList.hitTest(mouseX, mouseY);
        if (hovered != TalkboxScreenConstants.NONE && hovered != view.selectedChoice()) {
            intents.select(hovered);
            choiceList.hold(view.selectedChoice());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (view.cinematicActive()) {
            if (event.button() == TalkboxKeys.MOUSE_PRIMARY && view.mode() == ConversationMode.LINES && layout.insideBox(mouseX, mouseY)) {
                intents.advance();
                return true;
            }
            return false;
        }
        if (view.backlogOpen() || event.button() != TalkboxKeys.MOUSE_PRIMARY) {
            return super.mouseClicked(event, doubleClick);
        }
        if (pencil.clicked(mouseX, mouseY)) {
            intents.edit();
            return true;
        }
        ConversationMode mode = view.mode();
        if (mode == ConversationMode.CHOICES) {
            int hovered = choiceList.hitTest(mouseX, mouseY);
            if (hovered != TalkboxScreenConstants.NONE) {
                intents.choose(hovered);
                return true;
            }
            return false;
        }
        if (mode == ConversationMode.HAND_IN) {
            if (handInPanel.offerButton().clicked(mouseX, mouseY)) {
                offerHandIn();
                return true;
            }
            if (handInPanel.cancelButton().clicked(mouseX, mouseY)) {
                intents.offerHandIn(0);
                return true;
            }
        }
        if (mode == ConversationMode.LINES && layout.insideBox(mouseX, mouseY)) {
            intents.advance();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (view.cinematicActive()) {
            return false;
        }
        if (view.backlogOpen()) {
            backlog.scroll(scrollY, font);
            return true;
        }
        if (view.mode() == ConversationMode.CHOICES && choiceList.scroll(mouseX, mouseY, scrollY)) {
            selectHovered(mouseX, mouseY);
            return true;
        }
        if (scrollY > 0 && layout.insideBox(mouseX, mouseY)) {
            intents.toggleBacklog();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        intents.close();
    }

    @Override
    public void removed() {
        heldAnswerKey = 0;
        setFastForward(false);
        services.hud().setHidden(false);
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return services.pauseRequested().getAsBoolean() && !view.cinematicActive();
    }

    private void offerHandIn() {
        view.handIn().filter(handInPanel::canOffer).ifPresent(handIn -> intents.offerHandIn(handIn.totalCount()));
    }

    private void setFastForward(boolean held) {
        if (held != fastForwardHeld) {
            fastForwardHeld = held;
            intents.fastForward(held);
        }
    }

    private static float clampOpacity(float value) {
        return Float.isNaN(value) ? 1f : Math.max(0f, Math.min(1f, value));
    }
}
