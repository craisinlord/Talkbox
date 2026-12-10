package com.craisinlord.talkbox.client.core;

import com.craisinlord.talkbox.client.screen.BacklogEntry;
import com.craisinlord.talkbox.client.screen.BoxPhase;
import com.craisinlord.talkbox.client.screen.ChoiceView;
import com.craisinlord.talkbox.client.screen.ConversationIntents;
import com.craisinlord.talkbox.client.screen.ConversationMode;
import com.craisinlord.talkbox.client.screen.ConversationView;
import com.craisinlord.talkbox.client.screen.PortraitSpec;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.conversation.HandInView;
import com.craisinlord.talkbox.core.client.conversation.InputView;
import com.craisinlord.talkbox.core.client.conversation.SpeakerPresentation;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class CoreConversationAdapter implements ConversationView, ConversationIntents {
    private static final float FULLY_OPEN = 1f;

    private final TalkboxClientController controller;
    private final LongSupplier clock;
    private final Supplier<String> playerName;
    private List<com.craisinlord.talkbox.core.client.conversation.ChoiceView> choiceSource;
    private List<ChoiceView> choices = List.of();
    private List<com.craisinlord.talkbox.core.client.conversation.BacklogEntry> backlogSource;
    private int backlogSize = -1;
    private List<BacklogEntry> backlog = List.of();

    public CoreConversationAdapter(TalkboxClientController controller, LongSupplier clock, Supplier<String> playerName) {
        this.controller = controller;
        this.clock = clock;
        this.playerName = playerName;
    }

    private com.craisinlord.talkbox.core.client.conversation.ConversationView core() {
        return controller.conversation();
    }

    @Override
    public ThemeDefinition theme() {
        return core().theme();
    }

    @Override
    public BoxPhase phase() {
        if (core().isClosing()) {
            return BoxPhase.CLOSING;
        }
        return core().transitionProgress() < FULLY_OPEN ? BoxPhase.OPENING : BoxPhase.OPEN;
    }

    @Override
    public ThemeDefinition.Transition transition() {
        return core().activeTransition();
    }

    @Override
    public float transitionProgress() {
        return core().isActive() ? core().transitionProgress() : 0f;
    }

    @Override
    public ConversationMode mode() {
        if (core().input().isPresent()) {
            return ConversationMode.INPUT;
        }
        if (core().handIn().isPresent()) {
            return ConversationMode.HAND_IN;
        }
        return core().choicesVisible() ? ConversationMode.CHOICES : ConversationMode.LINES;
    }

    @Override
    public AccessibilitySettings accessibility() {
        return controller.defaultFrameOptions().accessibility();
    }

    @Override
    public float boxOpacityScale() {
        return (float) controller.preferences().effectiveBoxOpacity();
    }

    @Override
    public boolean hidesHud() {
        return core().isActive();
    }

    @Override
    public String speakerName() {
        SpeakerPresentation speaker = core().speaker();
        return speaker == null ? "" : speaker.name();
    }

    @Override
    public int speakerNameColor() {
        SpeakerPresentation speaker = core().speaker();
        return speaker == null ? theme().nameColor() : speaker.nameColor();
    }

    @Override
    public PortraitSpec portrait() {
        SpeakerPresentation speaker = core().speaker();
        if (speaker == null || !speaker.hasPortrait()) {
            return PortraitSpec.NONE;
        }
        if (speaker.portrait() != null) {
            return PortraitSpec.texture(speaker.portrait());
        }
        Integer entity = core().playerSpeaking() ? Integer.valueOf(PortraitSpec.LOCAL_PLAYER) : core().speakerEntity();
        if (entity == null) {
            return PortraitSpec.NONE;
        }
        return speaker.livePortrait() ? PortraitSpec.entity(entity) : PortraitSpec.face(entity);
    }

    @Override
    public int textHeight(int maxWidth) {
        controller.frame(clock.getAsLong(), maxWidth + theme().padding().horizontal());
        TextLayout layout = core().layout();
        return layout == null ? 0 : (int) Math.ceil(layout.height());
    }

    @Override
    public void fillText(DrawList out, int maxWidth, long nowMs) {
        controller.fillDrawList(out, nowMs);
    }

    @Override
    public boolean continueVisible() {
        return core().continueIndicatorVisible();
    }

    @Override
    public List<ChoiceView> choices() {
        List<com.craisinlord.talkbox.core.client.conversation.ChoiceView> source = core().choices();
        if (source != choiceSource) {
            List<ChoiceView> mapped = new ArrayList<>(source.size());
            for (com.craisinlord.talkbox.core.client.conversation.ChoiceView choice : source) {
                mapped.add(new ChoiceView(choice.plainText(), choice.locked(), choice.dimmed(), choice.lockedHint()));
            }
            choices = List.copyOf(mapped);
            choiceSource = source;
        }
        return choices;
    }

    @Override
    public int selectedChoice() {
        return core().selectedChoice();
    }

    @Override
    public boolean fillChoice(int index, DrawList out, int maxWidth) {
        return controller.fillChoice(index, out, maxWidth, controller.defaultFrameOptions());
    }

    @Override
    public TextLayout choiceLayout(int index, int maxWidth) {
        return controller.choiceLayout(index, maxWidth);
    }

    @Override
    public int inputMaxLength() {
        return core().input().map(InputView::maxLength).orElse(0);
    }

    @Override
    public List<BacklogEntry> backlog() {
        List<com.craisinlord.talkbox.core.client.conversation.BacklogEntry> source = core().backlog();
        if (source != backlogSource || source.size() != backlogSize) {
            List<BacklogEntry> mapped = new ArrayList<>(source.size());
            for (com.craisinlord.talkbox.core.client.conversation.BacklogEntry entry : source) {
                String speaker = entry.playerReply() ? playerName.get() : entry.speakerName();
                int color = entry.playerReply() ? theme().nameColor() : entry.nameColor();
                mapped.add(new BacklogEntry(speaker, color, entry.text()));
            }
            backlog = List.copyOf(mapped);
            backlogSource = source;
            backlogSize = source.size();
        }
        return backlog;
    }

    @Override
    public boolean backlogOpen() {
        return core().backlogOpen();
    }

    @Override
    public void advance() {
        controller.advanceOrSkip();
    }

    @Override
    public void fastForward(boolean held) {
        controller.setFastForward(held);
    }

    @Override
    public void select(int index) {
        controller.highlightChoice(index);
    }

    @Override
    public void moveChoice(int delta) {
        controller.moveSelection(delta);
    }

    @Override
    public void choose(int index) {
        controller.selectChoice(index);
    }

    @Override
    public void submitInput(String text) {
        controller.submitInput(text);
    }

    @Override
    public void toggleBacklog() {
        controller.toggleBacklog();
    }

    @Override
    public Optional<HandInView> handIn() {
        return core().handIn();
    }

    @Override
    public boolean cinematicActive() {
        return controller.cinematicHidesConversation();
    }

    @Override
    public void offerHandIn(int count) {
        controller.offerHandIn(count);
    }

    @Override
    public void close() {
        controller.close();
    }

    @Override
    public boolean canEdit() {
        return controller.canEdit();
    }

    @Override
    public void edit() {
        controller.editCurrent();
    }
}
