package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.ClientMusic;
import com.craisinlord.talkbox.core.client.camera.CameraDirector;
import com.craisinlord.talkbox.core.client.camera.CameraMove;
import com.craisinlord.talkbox.core.client.camera.CameraPresets;
import com.craisinlord.talkbox.core.client.camera.CameraTune;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.Advance;
import com.craisinlord.talkbox.core.net.message.Choose;
import com.craisinlord.talkbox.core.net.message.CloseConversation;
import com.craisinlord.talkbox.core.net.message.CloseRequest;
import com.craisinlord.talkbox.core.net.message.ConversationCast;
import com.craisinlord.talkbox.core.net.message.ConversationPause;
import com.craisinlord.talkbox.core.net.message.HandInOffer;
import com.craisinlord.talkbox.core.net.message.LineCue;
import com.craisinlord.talkbox.core.net.message.OpenConversation;
import com.craisinlord.talkbox.core.net.message.PromptKind;
import com.craisinlord.talkbox.core.net.message.RequestHandIn;
import com.craisinlord.talkbox.core.net.message.RequestInput;
import com.craisinlord.talkbox.core.net.message.ServerboundMessage;
import com.craisinlord.talkbox.core.net.message.ShowChoices;
import com.craisinlord.talkbox.core.net.message.ShowLine;
import com.craisinlord.talkbox.core.net.message.SubmitInput;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.present.draw.DialogueFrameRenderer;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.draw.FrameOptions;
import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.effect.ThemeAnimations;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ConversationController {
    public static final int ADVANCE_DEBOUNCE_MS = 150;
    public static final int FAST_FORWARD_DWELL_MS = 80;
    public static final int AUTO_ADVANCE_MS_PER_CHAR = 30;
    public static final int TICKS_PER_SECOND = 20;

    private static final String STOP_MUSIC = "stop";
    private static final String NO_MUSIC = "none";
    private static final int NO_CUES = -1;

    private final ClientPlatform platform;
    private final ClientContentStore content;
    private final Supplier<ClientPreferences> preferences;
    private final Supplier<SyncedServerSettings> settings;
    private final Consumer<ServerboundMessage> outbox;
    private final LineBuilder lines;
    private final LinePlayback playback;
    private final LineVoice voice;
    private final ScreenLifecycle screen;
    private final ConversationState state = new ConversationState();
    private final CameraDirector director = new CameraDirector();
    private boolean autoCamera;
    private boolean fastForward;
    private int cueSeq = NO_CUES;
    private int cuesReached;
    private int cuesSent;
    private ClientPreferences optionsSource;
    private FrameOptions cachedOptions = FrameOptions.DEFAULT;

    public ConversationController(ClientPlatform platform, ClientContentStore content,
            Supplier<ClientPreferences> preferences, Supplier<SyncedServerSettings> settings,
            Supplier<String> playerName, Consumer<ServerboundMessage> outbox, ClientMusic music) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.content = Objects.requireNonNull(content, "content");
        this.preferences = Objects.requireNonNull(preferences, "preferences");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.lines = new LineBuilder(platform, content, preferences, settings,
                Objects.requireNonNull(playerName, "playerName"));
        this.playback = new LinePlayback(platform, preferences, new Effects());
        this.voice = new LineVoice(platform);
        this.screen = new ScreenLifecycle(platform, preferences, settings, Objects.requireNonNull(music, "music"), content::cameras);
    }

    public ConversationView view() {
        return state;
    }

    public void open(OpenConversation message) {
        if (state.isActive()) {
            finishClose();
        }
        long now = platform.nowMillis();
        state.begin(message, openingTheme(message), preferences.get().backlogSize(), now);
        director.reset();
        autoCamera = CameraPresets.AUTO.equals(message.cameraPreset());
        screen.open(message);
        updateTransition(now);
    }

    public void showLine(ShowLine message) {
        if (!accepts(message.sessionId(), message.seq(), "ShowLine")) {
            return;
        }
        screen.promptShown();
        String source = ClientText.lineSource(platform, message.translateKey(), message.markup(), message.values());
        LineRequest request = new LineRequest(message.seq(), message.lineRef(), message.speakerId(), source,
                message.mood(), message.voiceClip(), message.seenBefore(),
                message.nameOverride() != null ? ClientText.name(platform, message.nameKey(), message.nameOverride())
                        : state.castName(message.speakerId()));
        state.useTheme(themeFor(message.speakerId()));
        ActiveLine built = lines.build(request, state.theme());
        state.showLine(message.seq(), built);
        cueSeq = message.seq();
        cuesReached = 0;
        cuesSent = 0;
        focusSpeaker(message.speakerId());
        if (autoCamera) {
            direct(director.line(built.text().text()));
        }
        boolean skipped = fastForward && message.seenBefore();
        voice.play(skipped ? null : message.voiceClip(), (float) preferences.get().voiceVolume(), platform.nowMillis());
    }

    public void showChoices(ShowChoices message) {
        if (!accepts(message.sessionId(), message.seq(), "ShowChoices")) {
            return;
        }
        screen.promptShown();
        ActiveLine prompt = promptLine(message.seq(),
                ClientText.lineSource(platform, message.promptKey(), nullToEmpty(message.prompt()), message.values()), message.speakerId(),
                ClientText.name(platform, message.speakerNameKey(), message.speakerName()));
        String npcName = prompt != null ? prompt.presentation().name() : state.currentSpeakerName();
        List<ChoiceView> options = new ArrayList<>(message.choices().size());
        for (ShowChoices.Option option : message.choices()) {
            options.add(new ChoiceView(options.size(), option.key(),
                    lines.parse(ClientText.lineSource(platform, option.textKey(), option.text(), message.values()), npcName, "choice " + option.key()),
                    option.locked(), hint(option, npcName, message.values()), option.dimmed()));
        }
        state.showChoices(message.seq(), prompt, new ChoiceMenu(options, message.timeoutTicks()));
        if (autoCamera) {
            direct(director.choices());
        }
    }

    public void requestHandIn(RequestHandIn message) {
        if (!accepts(message.sessionId(), message.seq(), "RequestHandIn")) {
            return;
        }
        screen.promptShown();
        ActiveLine prompt = promptLine(message.seq(), ClientText.lineSource(platform, message.promptKey(), message.prompt(), message.values()),
                message.speakerId(), ClientText.name(platform, message.speakerNameKey(), message.speakerName()));
        String text = prompt == null ? "" : prompt.text().text();
        state.requestHandIn(message.seq(), prompt,
                new HandInView(text, message.items().stream()
                        .map(item -> new HandInView.Entry(item.itemId(), item.isTag(), item.count()))
                        .toList()));
        if (autoCamera) {
            direct(director.handIn());
        }
    }

    public void requestInput(RequestInput message) {
        if (!accepts(message.sessionId(), message.seq(), "RequestInput")) {
            return;
        }
        screen.promptShown();
        ActiveLine prompt = promptLine(message.seq(), ClientText.lineSource(platform, message.promptKey(), message.prompt(), message.values()),
                message.speakerId(), ClientText.name(platform, message.speakerNameKey(), message.speakerName()));
        String text = prompt == null ? "" : prompt.text().text();
        state.requestInput(message.seq(), prompt, new InputView(text, message.maxLength()));
    }

    public void cast(ConversationCast message) {
        if (state.matches(message.sessionId())) {
            state.setCast(message.members().stream().map(member -> new ConversationCast.Member(member.speaker(), member.entity(),
                    ClientText.name(platform, member.nameKey(), member.name()))).toList());
        }
    }

    private void focusSpeaker(TbId speaker) {
        Integer entity = state.castEntity(speaker);
        if (entity != null && !entity.equals(state.focusEntity())) {
            state.focusOn(entity);
            if (!autoCamera) {
                screen.focus(entity, state.cameraPreset(), state.cameraTune(), state.fovOverride(), CameraMove.DEFAULT);
            }
        }
    }

    private void direct(CameraDirector.Shot shot) {
        if (state.focusEntity() != null && !CameraDirector.holds(shot)) {
            screen.focus(state.focusEntity(), shot.preset(), shot.tune(), state.fovOverride(), shot.move());
        }
    }

    public void pause(ConversationPause message) {
        if (state.matches(message.sessionId())) {
            screen.worldPaused(message.paused());
        }
    }

    public void close(CloseConversation message) {
        if (state.matches(message.sessionId())) {
            beginClosing(platform.nowMillis());
        }
    }

    public void frame(long nowMs, float boxWidth) {
        if (!state.isActive()) {
            return;
        }
        play(nowMs);
        ActiveLine line = state.line();
        if (state.isActive() && line != null) {
            ensureLayout(line, boxWidth);
        }
    }

    private void play(long nowMs) {
        updateTransition(nowMs);
        ActiveLine line = state.line();
        if (!state.isActive() || line == null) {
            return;
        }
        line.advance(nowMs, playback);
        sendCues();
        if (fastForward) {
            fastForwardStep(line, nowMs);
        }
    }

    public void fillDrawList(DrawList out, long nowMs) {
        fillDrawList(out, nowMs, defaultFrameOptions());
    }

    public void fillDrawList(DrawList out, long nowMs, FrameOptions options) {
        Objects.requireNonNull(out, "out");
        Objects.requireNonNull(options, "options");
        ActiveLine line = state.line();
        TextLayout layout = line == null ? null : line.currentLayout();
        if (layout == null) {
            out.reset(List.of(), List.of());
            return;
        }
        DialogueFrameRenderer.fill(out, layout, line.revealedCount(), line.timeMs(), line.revealTimes(),
                withTransition(options));
    }

    public boolean fillChoice(int index, DrawList out, float width, FrameOptions options) {
        ChoiceMenu menu = state.choiceMenu();
        ActiveLine line = state.line();
        if (menu == null || index < 0 || index >= menu.options().size()) {
            out.reset(List.of(), List.of());
            return false;
        }
        TextLayout layout = layoutChoice(menu, index, width);
        DialogueFrameRenderer.fill(out, layout, layout.textLength(), line == null ? 0L : line.timeMs(),
                RevealTimes.INSTANT, withTransition(options));
        return true;
    }

    public TextLayout choiceLayout(int index, float width) {
        ChoiceMenu menu = state.choiceMenu();
        return menu == null || index < 0 || index >= menu.options().size() ? null : layoutChoice(menu, index, width);
    }

    private TextLayout layoutChoice(ChoiceMenu menu, int index, float width) {
        ThemeDefinition theme = state.theme();
        SpeakerDefinition speaker = state.line() == null ? null : state.line().speaker();
        return menu.layout(index, layoutOptions(width, menu.colorFor(index, theme.choiceColors()), speaker),
                ColorResolver.of(speaker, theme), platform.glyphMetrics());
    }

    public FrameOptions defaultFrameOptions() {
        ClientPreferences prefs = preferences.get();
        if (prefs != optionsSource) {
            AccessibilitySettings accessibility = new AccessibilitySettings(prefs.reduceMotion(), 1f, prefs.highContrast(),
                    (float) prefs.textScale());
            cachedOptions = FrameOptions.DEFAULT.withAccessibility(accessibility);
            optionsSource = prefs;
        }
        return cachedOptions;
    }

    public void tick() {
        screen.tick();
        if (!state.isActive()) {
            return;
        }
        long now = platform.nowMillis();
        play(now);
        ChoiceMenu menu = state.choiceMenu();
        if (menu != null) {
            menu.tick();
        }
        voice.tick(now);
        autoAdvance(now);
    }

    public void advanceOrSkip() {
        if (state.phase() != ConversationState.Phase.OPEN) {
            return;
        }
        long now = platform.nowMillis();
        ActiveLine line = state.line();
        if (line != null && !line.isComplete()) {
            line.skip(now, playback);
            sendCues();
            return;
        }
        if (!state.canAnswer(PromptKind.LINE)) {
            return;
        }
        if (line != null && now - line.completedAtMs() < ADVANCE_DEBOUNCE_MS) {
            return;
        }
        sendAdvance();
    }

    public void setFastForward(boolean held) {
        fastForward = held && state.isActive();
    }

    public boolean selectChoice(int index) {
        ChoiceMenu menu = state.choiceMenu();
        if (menu == null || !state.canAnswer(PromptKind.CHOICES) || !state.choicesVisible()
                || !menu.select(index)) {
            return false;
        }
        ChoiceView choice = menu.options().get(index);
        send(new Choose(state.sessionId(), state.pendingSeq(), choice.key()));
        state.addBacklog(new BacklogEntry(null, "", 0, choice.plainText(), true));
        return true;
    }

    public boolean highlightChoice(int index) {
        ChoiceMenu menu = state.choiceMenu();
        return menu != null && state.canAnswer(PromptKind.CHOICES) && menu.select(index);
    }

    public void moveSelection(int delta) {
        ChoiceMenu menu = state.choiceMenu();
        if (menu != null && state.canAnswer(PromptKind.CHOICES)) {
            menu.move(delta);
        }
    }

    public void confirm() {
        ActiveLine line = state.line();
        ChoiceMenu menu = state.choiceMenu();
        if (menu != null && state.choicesVisible()) {
            selectChoice(menu.selected());
        } else if ((line != null && !line.isComplete()) || state.canAnswer(PromptKind.LINE)) {
            advanceOrSkip();
        }
    }

    public boolean submitInput(String text) {
        InputView input = state.input().orElse(null);
        if (input == null || !state.canAnswer(PromptKind.INPUT)) {
            return false;
        }
        String clamped = input.clamp(text);
        if (clamped.length() > NetLimits.MAX_INPUT_CHARS) {
            clamped = clamped.substring(0, NetLimits.MAX_INPUT_CHARS);
        }
        send(new SubmitInput(state.sessionId(), state.pendingSeq(), clamped));
        state.addBacklog(new BacklogEntry(null, "", 0, clamped, true));
        return true;
    }

    public boolean offerHandIn(int count) {
        if (state.handIn().isEmpty() || !state.canAnswer(PromptKind.HAND_IN)) {
            return false;
        }
        int clamped = Math.max(0, Math.min(NetLimits.MAX_HAND_IN_COUNT, count));
        send(new HandInOffer(state.sessionId(), state.pendingSeq(), clamped));
        return true;
    }

    public void requestClose() {
        if (state.phase() != ConversationState.Phase.OPEN) {
            return;
        }
        outbox.accept(new CloseRequest(state.sessionId()));
        beginClosing(platform.nowMillis());
    }

    public void toggleBacklog() {
        if (state.phase() == ConversationState.Phase.OPEN) {
            state.toggleBacklog();
        }
    }

    public void preferencesChanged(ClientPreferences prefs) {
        state.resizeBacklog(prefs.backlogSize());
    }

    public void reset() {
        voice.stop();
        if (state.isActive()) {
            screen.close();
        }
        state.clear();
        fastForward = false;
    }

    int layoutBuilds() {
        ActiveLine line = state.line();
        return line == null ? 0 : line.layoutBuilds();
    }

    private boolean accepts(UUID session, int seq, String kind) {
        if (state.accepts(session, seq)) {
            return true;
        }
        platform.log().debug("Talkbox ignored stale " + kind + " seq " + seq + " for session " + session);
        return false;
    }

    private String hint(ShowChoices.Option option, String npcName, List<TextValue> values) {
        if (option.lockedHint() == null) {
            return null;
        }
        return lines.parse(ClientText.lineSource(platform, option.lockedHintKey(), option.lockedHint(), values), npcName, "hint " + option.key())
                .text();
    }

    private static String nullToEmpty(String text) {
        return text == null ? "" : text;
    }

    private ActiveLine promptLine(int seq, String text, TbId speakerId, String speakerName) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        TbId last = state.promptSpeaker(ClientContentStore.FALLBACK_SPEAKER_ID);
        TbId speaker = speakerId == null ? last : speakerId;
        LineRequest request = new LineRequest(seq, "prompt#" + seq, speaker, text, "", null, false, promptName(speaker, last, speakerName));
        state.useTheme(themeFor(speaker));
        focusSpeaker(speaker);
        return lines.build(request, state.theme());
    }

    private String promptName(TbId speaker, TbId last, String sent) {
        if (sent != null) {
            return sent;
        }
        return speaker.equals(last) && state.lastNameOverride() != null ? state.lastNameOverride() : state.castName(speaker);
    }

    private ThemeDefinition openingTheme(OpenConversation message) {
        TbId fallback = settings.get().defaultTheme();
        if (message.themeId() != null) {
            return content.theme(message.themeId(), fallback);
        }
        TbId first = message.speakerIds().isEmpty() ? null : message.speakerIds().get(0);
        TbId speakerTheme = content.findSpeaker(first).map(SpeakerDefinition::theme).orElse(null);
        return speakerTheme == null ? content.theme(fallback, null) : content.theme(speakerTheme, fallback);
    }

    private ThemeDefinition themeFor(TbId speakerId) {
        TbId speakerTheme = content.findSpeaker(speakerId).map(SpeakerDefinition::theme).orElse(null);
        if (state.themeFixed() || speakerTheme == null) {
            return state.baseTheme();
        }
        return content.theme(speakerTheme, state.baseTheme().id());
    }

    private void fastForwardStep(ActiveLine line, long nowMs) {
        if (!line.request().seenBefore() || !state.canAnswer(PromptKind.LINE)) {
            return;
        }
        if (!line.isComplete()) {
            line.skip(nowMs, playback);
            sendCues();
        } else if (nowMs - line.completedAtMs() >= FAST_FORWARD_DWELL_MS) {
            sendAdvance();
        }
    }

    private void autoAdvance(long nowMs) {
        ActiveLine line = state.line();
        ClientPreferences prefs = preferences.get();
        if (!prefs.autoAdvance() || fastForward || line == null || !line.isComplete()
                || !state.canAnswer(PromptKind.LINE)) {
            return;
        }
        long delay = prefs.autoAdvanceDelayMillis() + (long) line.length() * AUTO_ADVANCE_MS_PER_CHAR;
        if (nowMs - line.completedAtMs() >= delay && voice.silentFor(prefs.autoAdvanceDelayMillis(), nowMs)) {
            sendAdvance();
        }
    }

    private void sendCues() {
        ActiveLine line = state.line();
        if (cuesReached <= cuesSent || line == null || line.request().seq() != cueSeq || state.phase() != ConversationState.Phase.OPEN) {
            return;
        }
        cuesSent = cuesReached;
        outbox.accept(new LineCue(state.sessionId(), cueSeq, cuesSent));
    }

    private void sendAdvance() {
        send(new Advance(state.sessionId(), state.pendingSeq()));
    }

    private void send(ServerboundMessage message) {
        voice.stop();
        state.markAnswered();
        outbox.accept(message);
    }

    private void ensureLayout(ActiveLine line, float boxWidth) {
        ThemeDefinition theme = state.theme();
        float width = Math.min(theme.maxTextWidth(), boxWidth - theme.padding().horizontal());
        line.layout(layoutOptions(width, theme.textColor(), line.speaker()), platform.glyphMetrics());
    }

    private LayoutOptions layoutOptions(float width, int color, SpeakerDefinition speaker) {
        return new LayoutOptions(Math.max(1f, width), LayoutOptions.Alignment.LEFT, color, fontFor(speaker), 0f, textScale(),
                !preferences.get().cleanFont());
    }

    private float textScale() {
        return (float) preferences.get().textScale();
    }

    private TbId fontFor(SpeakerDefinition speaker) {
        if (speaker == null || speaker.font() == null || preferences.get().cleanFont()) {
            return LayoutOptions.MINECRAFT_DEFAULT_FONT;
        }
        return speaker.font();
    }

    private FrameOptions withTransition(FrameOptions options) {
        float alpha = ThemeAnimations.alpha(state.activeTransition(), state.transitionProgress());
        return alpha >= 1f ? options : options.withOpacity(options.opacity() * alpha);
    }

    private void beginClosing(long nowMs) {
        if (state.phase() != ConversationState.Phase.OPEN) {
            return;
        }
        voice.stop();
        state.startClosing(nowMs);
        fastForward = false;
        updateTransition(nowMs);
    }

    private void updateTransition(long nowMs) {
        ThemeDefinition theme = state.theme();
        if (state.phase() == ConversationState.Phase.OPEN) {
            state.setTransitionProgress(ThemeAnimations.progress(theme.openAnimation(), nowMs - state.openedAtMs()));
        } else if (state.phase() == ConversationState.Phase.CLOSING) {
            float progress = ThemeAnimations.progress(theme.closeAnimation(), nowMs - state.closingAtMs());
            state.setTransitionProgress(1f - progress);
            if (progress >= 1f) {
                finishClose();
            }
        }
    }

    private void finishClose() {
        voice.stop();
        screen.close();
        state.clear();
        fastForward = false;
    }

    private void music(String value, double fadeSeconds) {
        int ticks = (int) Math.round(Math.max(0, fadeSeconds) * TICKS_PER_SECOND);
        if (value == null || STOP_MUSIC.equals(value) || NO_MUSIC.equals(value)) {
            screen.stopMusic(ticks);
            return;
        }
        TbId music = TbId.tryParse(value, TbId.DEFAULT_NAMESPACE);
        if (music != null) {
            screen.playMusic(music, ticks);
        }
    }

    private final class Effects implements PlaybackSink {
        @Override
        public void mood(String mood) {
            ActiveLine line = state.line();
            if (line != null) {
                line.changeMood(mood);
            }
        }

        @Override
        public void music(String value, double fadeSeconds) {
            ConversationController.this.music(value, fadeSeconds);
        }

        @Override
        public void cue() {
            if (cuesReached < NetLimits.MAX_LINE_CUES) {
                cuesReached++;
            }
        }

        @Override
        public void camera(String preset, CameraTune tune, CameraMove move) {
            TbId id = TbId.tryParse(preset, TbId.DEFAULT_NAMESPACE);
            if (id != null) {
                state.useCamera(id, tune);
                screen.focus(state.focusEntity(), id, tune, state.fovOverride(), move);
            }
        }
    }
}
