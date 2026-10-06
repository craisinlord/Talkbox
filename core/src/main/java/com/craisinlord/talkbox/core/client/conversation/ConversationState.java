package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.camera.CameraTune;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.net.message.ConversationCast;
import com.craisinlord.talkbox.core.net.message.OpenConversation;
import com.craisinlord.talkbox.core.net.message.PromptKind;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.text.StyledText;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

final class ConversationState implements ConversationView {
    enum Phase { CLOSED, OPEN, CLOSING }

    private final Backlog backlog = new Backlog(0);
    private Phase phase = Phase.CLOSED;
    private UUID sessionId;
    private Integer npcEntityHandle;
    private List<TbId> speakerIds = List.of();
    private ThemeDefinition theme = ThemeDefinition.FALLBACK;
    private ThemeDefinition baseTheme = ThemeDefinition.FALLBACK;
    private boolean themeFixed;
    private final Map<TbId, ConversationCast.Member> cast = new LinkedHashMap<>();
    private Integer focusEntity;
    private TbId cameraPreset;
    private CameraTune cameraTune = CameraTune.NONE;
    private Float fovOverride;
    private long openedAtMs;
    private long closingAtMs;
    private float transitionProgress;
    private ActiveLine line;
    private ChoiceMenu choices;
    private HandInView handIn;
    private InputView input;
    private PromptKind pendingKind;
    private int pendingSeq = -1;
    private boolean answered;
    private int lastSeq = -1;
    private TbId lastSpeakerId;
    private String lastNameOverride;
    private boolean backlogOpen;

    void begin(OpenConversation message, ThemeDefinition sessionTheme, int backlogSize, long nowMs) {
        clear();
        phase = Phase.OPEN;
        sessionId = message.sessionId();
        npcEntityHandle = message.npcEntityHandle();
        speakerIds = message.speakerIds();
        focusEntity = message.npcEntityHandle();
        cameraPreset = message.cameraPreset();
        theme = sessionTheme;
        baseTheme = sessionTheme;
        themeFixed = message.themeId() != null;
        fovOverride = message.fovOverride();
        openedAtMs = nowMs;
        backlog.resize(backlogSize);
    }

    void clear() {
        phase = Phase.CLOSED;
        sessionId = null;
        npcEntityHandle = null;
        cast.clear();
        focusEntity = null;
        cameraPreset = null;
        cameraTune = CameraTune.NONE;
        speakerIds = List.of();
        theme = ThemeDefinition.FALLBACK;
        baseTheme = ThemeDefinition.FALLBACK;
        themeFixed = false;
        fovOverride = null;
        openedAtMs = 0L;
        closingAtMs = 0L;
        transitionProgress = 0f;
        line = null;
        clearPrompt();
        pendingKind = null;
        pendingSeq = -1;
        answered = false;
        lastSeq = -1;
        lastSpeakerId = null;
        lastNameOverride = null;
        backlogOpen = false;
        backlog.clear();
    }

    void useTheme(ThemeDefinition value) {
        theme = value;
    }

    ThemeDefinition baseTheme() {
        return baseTheme;
    }

    boolean themeFixed() {
        return themeFixed;
    }

    void setCast(List<ConversationCast.Member> members) {
        cast.clear();
        members.forEach(member -> cast.put(member.speaker(), member));
    }

    Integer castEntity(TbId speaker) {
        ConversationCast.Member member = cast.get(speaker);
        return member == null ? null : member.entity();
    }

    String castName(TbId speaker) {
        ConversationCast.Member member = cast.get(speaker);
        return member == null ? null : member.name();
    }

    Integer focusEntity() {
        return focusEntity;
    }

    void focusOn(Integer entity) {
        focusEntity = entity;
    }

    TbId cameraPreset() {
        return cameraPreset;
    }

    CameraTune cameraTune() {
        return cameraTune;
    }

    void useCamera(TbId preset, CameraTune tune) {
        cameraPreset = preset;
        cameraTune = tune;
    }

    boolean matches(UUID session) {
        return phase != Phase.CLOSED && sessionId != null && sessionId.equals(session);
    }

    boolean accepts(UUID session, int seq) {
        return phase == Phase.OPEN && sessionId.equals(session) && seq > lastSeq;
    }

    void showLine(int seq, ActiveLine newLine) {
        prompt(PromptKind.LINE, seq, newLine);
    }

    void showChoices(int seq, ActiveLine promptLine, ChoiceMenu menu) {
        prompt(PromptKind.CHOICES, seq, promptLine);
        choices = menu;
    }

    void requestHandIn(int seq, ActiveLine promptLine, HandInView view) {
        prompt(PromptKind.HAND_IN, seq, promptLine);
        handIn = view;
    }

    void requestInput(int seq, ActiveLine promptLine, InputView view) {
        prompt(PromptKind.INPUT, seq, promptLine);
        input = view;
    }

    boolean canAnswer(PromptKind kind) {
        return phase == Phase.OPEN && pendingKind == kind && !answered;
    }

    void markAnswered() {
        answered = true;
    }

    void addBacklog(BacklogEntry entry) {
        backlog.add(entry);
    }

    void resizeBacklog(int size) {
        backlog.resize(size);
    }

    void toggleBacklog() {
        backlogOpen = !backlogOpen;
    }

    void startClosing(long nowMs) {
        phase = Phase.CLOSING;
        closingAtMs = nowMs;
        backlogOpen = false;
    }

    void setTransitionProgress(float progress) {
        transitionProgress = progress;
    }

    Phase phase() {
        return phase;
    }

    long openedAtMs() {
        return openedAtMs;
    }

    long closingAtMs() {
        return closingAtMs;
    }

    Float fovOverride() {
        return fovOverride;
    }

    ActiveLine line() {
        return line;
    }

    ChoiceMenu choiceMenu() {
        return choices;
    }

    int pendingSeq() {
        return pendingSeq;
    }

    TbId promptSpeaker(TbId fallback) {
        if (lastSpeakerId != null) {
            return lastSpeakerId;
        }
        return speakerIds.isEmpty() ? fallback : speakerIds.get(0);
    }

    String lastNameOverride() {
        return lastNameOverride;
    }

    String currentSpeakerName() {
        return line == null ? "" : line.presentation().name();
    }

    @Override
    public boolean isActive() {
        return phase != Phase.CLOSED;
    }

    @Override
    public boolean isClosing() {
        return phase == Phase.CLOSING;
    }

    @Override
    public UUID sessionId() {
        return sessionId;
    }

    @Override
    public Integer npcEntityHandle() {
        return npcEntityHandle;
    }

    @Override
    public boolean playerSpeaking() {
        return line != null && ClientContentStore.PLAYER_SPEAKER_ID.equals(line.request().speakerId());
    }

    @Override
    public Integer speakerEntity() {
        if (line == null || playerSpeaking()) {
            return null;
        }
        return cast.isEmpty() ? npcEntityHandle : castEntity(line.request().speakerId());
    }

    @Override
    public List<Integer> actorEntities() {
        Set<Integer> actors = new LinkedHashSet<>();
        if (npcEntityHandle != null) {
            actors.add(npcEntityHandle);
        }
        for (ConversationCast.Member member : cast.values()) {
            if (member.entity() != null) {
                actors.add(member.entity());
            }
        }
        return List.copyOf(actors);
    }

    @Override
    public List<TbId> speakerIds() {
        return speakerIds;
    }

    @Override
    public ThemeDefinition theme() {
        return theme;
    }

    @Override
    public ThemeDefinition.Transition activeTransition() {
        return phase == Phase.CLOSING ? theme.closeAnimation() : theme.openAnimation();
    }

    @Override
    public float transitionProgress() {
        return transitionProgress;
    }

    @Override
    public boolean hasLine() {
        return line != null;
    }

    @Override
    public SpeakerPresentation speaker() {
        return line == null ? null : line.presentation();
    }

    @Override
    public StyledText text() {
        return line == null ? StyledText.EMPTY : line.text();
    }

    @Override
    public String plainText() {
        return text().text();
    }

    @Override
    public TextLayout layout() {
        return line == null ? null : line.currentLayout();
    }

    @Override
    public int revealedCount() {
        return line == null ? 0 : line.revealedCount();
    }

    @Override
    public int lineTimeMs() {
        return line == null ? 0 : line.timeMs();
    }

    @Override
    public boolean lineComplete() {
        return line == null || line.isComplete();
    }

    @Override
    public boolean lineSeenBefore() {
        return line != null && line.request().seenBefore();
    }

    @Override
    public boolean inNoskip() {
        return line != null && line.inNoskip();
    }

    @Override
    public boolean continueIndicatorVisible() {
        return canAnswer(PromptKind.LINE) && line != null && line.isComplete();
    }

    @Override
    public PromptKind pendingPrompt() {
        return pendingKind;
    }

    @Override
    public boolean awaitingServer() {
        return phase == Phase.OPEN && (pendingKind == null || answered);
    }

    @Override
    public boolean choicesVisible() {
        return choices != null && phase == Phase.OPEN && lineComplete();
    }

    @Override
    public List<ChoiceView> choices() {
        return choices == null ? List.of() : choices.options();
    }

    @Override
    public int selectedChoice() {
        return choices == null ? -1 : choices.selected();
    }

    @Override
    public int choiceTimeoutTicksRemaining() {
        return choices == null ? 0 : choices.remainingTicks();
    }

    @Override
    public float choiceTimeoutFraction() {
        return choices == null ? 0f : choices.timeoutFraction();
    }

    @Override
    public Optional<HandInView> handIn() {
        return Optional.ofNullable(handIn);
    }

    @Override
    public Optional<InputView> input() {
        return Optional.ofNullable(input);
    }

    @Override
    public List<BacklogEntry> backlog() {
        return backlog.entries();
    }

    @Override
    public boolean backlogOpen() {
        return backlogOpen;
    }

    private void prompt(PromptKind kind, int seq, ActiveLine newLine) {
        clearPrompt();
        lastSeq = seq;
        pendingKind = kind;
        pendingSeq = seq;
        answered = false;
        if (newLine != null) {
            line = newLine;
            lastSpeakerId = newLine.request().speakerId();
            lastNameOverride = newLine.request().nameOverride();
            SpeakerPresentation speaker = newLine.presentation();
            backlog.add(new BacklogEntry(speaker.speakerId(), speaker.name(), speaker.nameColor(),
                    newLine.text().text(), false));
        }
    }

    private void clearPrompt() {
        choices = null;
        handIn = null;
        input = null;
    }
}
