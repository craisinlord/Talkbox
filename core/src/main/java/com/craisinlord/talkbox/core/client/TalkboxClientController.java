package com.craisinlord.talkbox.core.client;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.client.BarkClientOptions;
import com.craisinlord.talkbox.core.bark.client.ClientBarkModel;
import com.craisinlord.talkbox.core.client.wand.NpcPickerModel;
import com.craisinlord.talkbox.core.emote.client.ClientEmoteModel;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.client.editor.QuickFixModel;
import com.craisinlord.talkbox.core.client.conversation.ConversationController;
import com.craisinlord.talkbox.core.client.conversation.ConversationView;
import com.craisinlord.talkbox.core.client.journal.JournalQuest;
import com.craisinlord.talkbox.core.client.journal.JournalSync;
import com.craisinlord.talkbox.core.client.journal.JournalView;
import com.craisinlord.talkbox.core.client.journal.QuestText;
import com.craisinlord.talkbox.core.client.toast.ItemToasts;
import com.craisinlord.talkbox.core.client.toast.PackToasts;
import com.craisinlord.talkbox.core.client.marker.MarkerLookup;
import com.craisinlord.talkbox.core.client.marker.MarkerModel;
import com.craisinlord.talkbox.core.client.npc.NpcLookModel;
import com.craisinlord.talkbox.core.client.npc.TooltipCover;
import com.craisinlord.talkbox.core.client.waypoint.WaypointModel;
import com.craisinlord.talkbox.core.client.waypoint.WaypointSinks;
import com.craisinlord.talkbox.core.client.prefs.PreferencesService;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.ClientPreferencesStore;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import com.craisinlord.talkbox.core.facing.FacingTurns;
import com.craisinlord.talkbox.core.gesture.client.ClientGestureModel;
import com.craisinlord.talkbox.core.net.ProtocolCheck;
import com.craisinlord.talkbox.core.net.frame.ClientboundReceiver;
import com.craisinlord.talkbox.core.net.frame.FrameCodec;
import com.craisinlord.talkbox.core.net.message.BarkClearMessage;
import com.craisinlord.talkbox.core.net.message.BarkShowMessage;
import com.craisinlord.talkbox.core.net.message.ClientReady;
import com.craisinlord.talkbox.core.net.message.ClientboundHandler;
import com.craisinlord.talkbox.core.net.message.ClientboundMessage;
import com.craisinlord.talkbox.core.net.message.CloseConversation;
import com.craisinlord.talkbox.core.net.message.ConversationCast;
import com.craisinlord.talkbox.core.net.message.ConversationPause;
import com.craisinlord.talkbox.core.net.message.DebugTrace;
import com.craisinlord.talkbox.core.net.message.EditorOpen;
import com.craisinlord.talkbox.core.net.message.EditorOpened;
import com.craisinlord.talkbox.core.net.message.EditorResult;
import com.craisinlord.talkbox.core.net.message.Hello;
import com.craisinlord.talkbox.core.net.message.ItemsReceived;
import com.craisinlord.talkbox.core.net.message.AbandonQuest;
import com.craisinlord.talkbox.core.net.message.MarkerUpdate;
import com.craisinlord.talkbox.core.net.message.NpcEmoteMessage;
import com.craisinlord.talkbox.core.net.message.NpcFacingMessage;
import com.craisinlord.talkbox.core.net.message.NpcGestureMessage;
import com.craisinlord.talkbox.core.net.message.NpcLookMessage;
import com.craisinlord.talkbox.core.net.message.OpenConversation;
import com.craisinlord.talkbox.core.net.message.OpenNpcPicker;
import com.craisinlord.talkbox.core.net.message.PickNpc;
import com.craisinlord.talkbox.core.net.message.ProtocolMismatch;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.net.message.QuestRemoved;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import com.craisinlord.talkbox.core.net.message.RelationshipSyncMessage;
import com.craisinlord.talkbox.core.net.message.RequestHandIn;
import com.craisinlord.talkbox.core.net.message.RequestInput;
import com.craisinlord.talkbox.core.net.message.SequenceCuesMessage;
import com.craisinlord.talkbox.core.net.message.SequenceEndMessage;
import com.craisinlord.talkbox.core.net.message.SequenceInputMessage;
import com.craisinlord.talkbox.core.net.message.SequenceMusicMessage;
import com.craisinlord.talkbox.core.net.message.SequenceSkipRequestMessage;
import com.craisinlord.talkbox.core.net.message.SequenceStartMessage;
import com.craisinlord.talkbox.core.net.message.ServerboundMessage;
import com.craisinlord.talkbox.core.net.message.ShowChoices;
import com.craisinlord.talkbox.core.net.message.ShowLine;
import com.craisinlord.talkbox.core.net.message.ShowToast;
import com.craisinlord.talkbox.core.net.message.SyncSettings;
import com.craisinlord.talkbox.core.net.message.TrackQuest;
import com.craisinlord.talkbox.core.net.message.TradeCatalogMessage;
import com.craisinlord.talkbox.core.net.message.TradeCatalogRequest;
import com.craisinlord.talkbox.core.net.message.TradeCloseMessage;
import com.craisinlord.talkbox.core.net.message.TradeClosed;
import com.craisinlord.talkbox.core.net.message.TradeOpenMessage;
import com.craisinlord.talkbox.core.net.message.TradePurchaseMessage;
import com.craisinlord.talkbox.core.net.message.TradePurchaseResultMessage;
import com.craisinlord.talkbox.core.net.message.TradeUpdateMessage;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.draw.FrameOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.sequence.SequenceEnums;
import com.craisinlord.talkbox.core.sequence.client.CinematicFrame;
import com.craisinlord.talkbox.core.sequence.client.CinematicView;
import com.craisinlord.talkbox.core.sequence.client.ClientSequenceModel;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceInput;
import com.craisinlord.talkbox.core.sequence.net.SequenceMusic;
import com.craisinlord.talkbox.core.sequence.net.SequencePayload;
import com.craisinlord.talkbox.core.sequence.net.SequenceSkipRequest;
import com.craisinlord.talkbox.core.trade.client.ClientTradeCatalog;
import com.craisinlord.talkbox.core.trade.client.ClientTradeModel;
import com.craisinlord.talkbox.core.trade.net.TradePurchase;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Matcher;

public final class TalkboxClientController implements ClientboundHandler {
    public static final int MAX_DEBUG_TRACES = 64;
    public static final String MISMATCH_TITLE_KEY = "talkbox.handshake.mismatch";
    public static final String MISMATCH_TITLE = "Talkbox version mismatch";
    public static final int SEQUENCE_MUSIC_END_FADE_TICKS = 20;

    private final ClientPlatform platform;
    private final TbLog log;
    private final FrameCodec codec;
    private final ClientboundReceiver receiver;
    private final ClientContentStore content;
    private final PreferencesService preferences;
    private final ConversationController conversation;
    private final JournalSync journal;
    private final ItemToasts itemToasts;
    private final PackToasts packToasts;
    private final MarkerModel markers = new MarkerModel();
    private final NpcLookModel npcLooks = new NpcLookModel();
    private final FacingTurns facingTurns = new FacingTurns();
    private final TooltipCover tooltipCover = new TooltipCover();
    private final WaypointModel waypoints = new WaypointModel();
    private final ClientTradeModel trade = new ClientTradeModel();
    private final ClientTradeCatalog tradeCatalog;
    private final CinematicView cinematicView;
    private final ClientSequenceModel cinematic;
    private boolean conversationOverCinematic;
    private final ClientBarkModel barks;
    private final ClientMusic music;
    private final ClientEmoteModel emotes;
    private final ClientGestureModel gestures;
    private final ArrayDeque<String> debugTraces = new ArrayDeque<>();
    private SyncedServerSettings serverSettings = SyncedServerSettings.DEFAULTS;
    private HandshakeStatus handshake = HandshakeStatus.WAITING;
    private String mismatchReason = "";
    private String serverModVersion = "";
    private boolean debugEnabled;
    private QuickFixModel quickFix;
    private Runnable sessionReset = this::reset;

    public TalkboxClientController(ClientPlatform platform) {
        this(platform, () -> null);
    }

    public TalkboxClientController(ClientPlatform platform, Supplier<String> playerName) {
        this(platform, playerName,
                new ClientPreferencesStore(PreferencesService.fileIn(platform.gameDirectory())));
    }

    public TalkboxClientController(ClientPlatform platform, Supplier<String> playerName,
            ClientPreferencesStore preferencesStore) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.log = platform.log();
        WaypointSinks.GLOBAL.setLog(log);
        this.tradeCatalog = new ClientTradeCatalog(log);
        this.codec = FrameCodec.standard();
        this.receiver = new ClientboundReceiver(codec, platform::nowMillis);
        this.content = new ClientContentStore(log);
        this.emotes = new ClientEmoteModel(content::emote, platform.barkVoice());
        this.gestures = new ClientGestureModel(content::gesture);
        this.preferences = new PreferencesService(preferencesStore, log);
        this.journal = new JournalSync(platform, () -> preferences.current().showToasts());
        this.itemToasts = new ItemToasts(platform, () -> preferences.current().showToasts());
        this.packToasts = new PackToasts(platform, () -> preferences.current().showToasts());
        this.music = new ClientMusic(platform);
        this.conversation = new ConversationController(platform, content, preferences::current,
                () -> serverSettings, playerName, this::send, music);
        this.cinematicView = Objects.requireNonNull(platform.ui().cinematicView(), "cinematicView");
        this.cinematic = new ClientSequenceModel(cinematicView, this::sendSequence, platform::nowMillis, preferences::current, content::cameras);
        this.barks = new ClientBarkModel(platform, content, preferences::current, BarkClientOptions.DEFAULT, platform.barkVoice());
        this.barks.blipsAllowed(() -> serverSettings().voiceBlips());
        this.barks.defaultTheme(() -> serverSettings().defaultTheme());
        preferences.addListener(conversation::preferencesChanged);
        preferences.addListener(prefs -> barks.setShowBarks(prefs.showBarks()));
        preferences.addListener(prefs -> content.setThemeOverride(prefs.effectiveTheme()));
        preferences.load();
    }

    public void receive(byte[] frame) {
        Optional<ClientboundMessage> message;
        try {
            message = receiver.receive(frame);
        } catch (MalformedMessageException e) {
            log.warn("Talkbox dropped a malformed frame: " + e.getMessage());
            return;
        }
        message.ifPresent(this::handle);
    }

    public void handle(ClientboundMessage message) {
        try {
            message.dispatch(this);
        } catch (RuntimeException e) {
            log.error("Talkbox failed to handle " + message.getClass().getSimpleName(), e);
        }
    }

    public ContentProblems reloadContent(Map<TbId, JsonObject> speakers, Map<TbId, JsonObject> themes) {
        barks.clearAll();
        return content.reload(speakers, themes);
    }

    public ContentProblems reloadContent(Map<String, Map<TbId, JsonObject>> byCategory) {
        barks.clearAll();
        return content.reload(byCategory);
    }

    public void frame(long nowMs, float boxWidth) {
        conversation.frame(nowMs, boxWidth);
    }

    public void fillDrawList(DrawList out, long nowMs) {
        conversation.fillDrawList(out, nowMs);
    }

    public void fillDrawList(DrawList out, long nowMs, FrameOptions options) {
        conversation.fillDrawList(out, nowMs, options);
    }

    public boolean fillChoice(int index, DrawList out, float width, FrameOptions options) {
        return conversation.fillChoice(index, out, width, options);
    }

    public TextLayout choiceLayout(int index, float width) {
        return conversation.choiceLayout(index, width);
    }

    public FrameOptions defaultFrameOptions() {
        return conversation.defaultFrameOptions();
    }

    public CinematicFrame cinematicFrame() {
        return cinematic.frame();
    }

    public void tick() {
        receiver.expireStale();
        if (handshake == HandshakeStatus.READY && tradeCatalog.takeRequest()) {
            send(new TradeCatalogRequest());
        }
        conversation.tick();
        if (quickFix != null) {
            quickFix.tick(platform.nowMillis());
        }
        barks.update(platform.nowMillis());
        emotes.update(platform.nowMillis());
        gestures.update(platform.nowMillis());
    }

    public void advanceOrSkip() {
        if (cinematic.onAdvancePressed()) {
            return;
        }
        conversation.advanceOrSkip();
    }

    public void setSkipHeld(boolean held) {
        cinematic.setSkipHeld(held);
    }

    public boolean tradeSelect(int index) {
        return trade.select(index);
    }

    public boolean tradeSelectKey(String key) {
        return trade.selectKey(key);
    }

    public boolean tradeMoveSelection(int delta) {
        return trade.moveSelection(delta);
    }

    public boolean tradeSetQuantity(int quantity) {
        return trade.setQuantity(quantity);
    }

    public boolean tradeAdjustQuantity(int delta) {
        return trade.adjustQuantity(delta);
    }

    public boolean tradeSetMaxQuantity() {
        return trade.setMaxQuantity();
    }

    public boolean tradePurchase() {
        Optional<TradePurchase> purchase = trade.purchase();
        purchase.ifPresent(message -> send(new TradePurchaseMessage(message)));
        return purchase.isPresent();
    }

    public boolean tradeClose() {
        Optional<TradeClosed> closed = trade.close();
        closed.ifPresent(this::send);
        if (closed.isPresent()) {
            platform.ui().closeTradeScreen();
        }
        return closed.isPresent();
    }

    public void setFastForward(boolean held) {
        conversation.setFastForward(held);
    }

    public boolean selectChoice(int index) {
        return conversation.selectChoice(index);
    }

    public boolean highlightChoice(int index) {
        return conversation.highlightChoice(index);
    }

    public void moveSelection(int delta) {
        conversation.moveSelection(delta);
    }

    public void confirm() {
        conversation.confirm();
    }

    public boolean submitInput(String text) {
        return conversation.submitInput(text);
    }

    public boolean offerHandIn(int count) {
        return conversation.offerHandIn(count);
    }

    public void close() {
        conversation.requestClose();
    }

    public void toggleBacklog() {
        conversation.toggleBacklog();
    }

    public boolean trackQuest(TbId questId, boolean tracked) {
        Optional<TrackQuest> message = journal.track(questId, tracked);
        message.ifPresent(this::send);
        return message.isPresent();
    }

    public boolean abandonQuest(TbId questId) {
        boolean allowed = journal.view().find(questId).map(JournalQuest::canAbandon).orElse(false);
        if (allowed) {
            send(new AbandonQuest(questId));
        }
        return allowed;
    }

    public ClientPreferences preferences() {
        return preferences.current();
    }

    public boolean updatePreferences(ClientPreferences next) {
        return preferences.update(next);
    }

    public ConversationView conversation() {
        return conversation.view();
    }

    public JournalView journal() {
        return journal.view();
    }

    public MarkerLookup markers() {
        return markers;
    }

    public NpcLookModel npcLooks() {
        return npcLooks;
    }

    public FacingTurns facingTurns() {
        return facingTurns;
    }

    public void tooltipShown(int entityId) {
        tooltipCover.shown(entityId, platform.nowMillis());
    }

    public boolean showsNameplate(int entityId) {
        return !hidesNameplates() && !tooltipCover.covers(entityId, platform.nowMillis());
    }

    public boolean hidesNameplates() {
        return conversation.view().isActive() || cinematic.isActive();
    }

    public boolean hidesHand() {
        return conversation.view().isActive();
    }

    public WaypointModel waypoints() {
        return waypoints;
    }

    public QuestText questText() {
        return journal.text();
    }

    public long nowMillis() {
        return platform.nowMillis();
    }

    public ClientTradeModel trade() {
        return trade;
    }

    public ClientTradeCatalog tradeCatalog() {
        return tradeCatalog;
    }

    public boolean cinematicHidesConversation() {
        return cinematic.isActive() && !conversationOverCinematic;
    }

    public ClientSequenceModel cinematic() {
        return cinematic;
    }

    public ClientBarkModel barks() {
        return barks;
    }

    public ClientGestureModel gestures() {
        return gestures;
    }

    public ClientEmoteModel emotes() {
        return emotes;
    }

    public ClientContentStore content() {
        return content;
    }

    public SyncedServerSettings serverSettings() {
        return serverSettings;
    }

    public HandshakeStatus handshakeStatus() {
        return handshake;
    }

    public Optional<String> mismatchReason() {
        return handshake == HandshakeStatus.MISMATCH ? Optional.of(mismatchReason) : Optional.empty();
    }

    public String serverModVersion() {
        return serverModVersion;
    }

    public List<String> debugTraces() {
        return List.copyOf(debugTraces);
    }

    public boolean debugEnabled() {
        return debugEnabled;
    }

    public void setSessionReset(Runnable reset) {
        sessionReset = Objects.requireNonNull(reset, "reset");
    }

    public void reset() {
        if (trade.isOpen()) {
            platform.ui().closeTradeScreen();
        }
        if (quickFix != null) {
            quickFix = null;
            platform.ui().closeQuickFix();
        }
        trade.reset();
        tradeCatalog.clear();
        if (cinematic.isActive()) {
            cinematic.reset();
            cinematicView.end(SequenceEnd.Reason.CANCELLED);
        }
        barks.clearAll();
        emotes.clearAll();
        gestures.clearAll();
        conversation.reset();
        conversationOverCinematic = false;
        music.reset();
        journal.reset();
        markers.clear();
        npcLooks.clear();
        facingTurns.clear();
        tooltipCover.clear();
        waypoints.clear();
        receiver.reset();
        debugTraces.clear();
        debugEnabled = false;
        serverSettings = SyncedServerSettings.DEFAULTS;
        handshake = HandshakeStatus.WAITING;
        mismatchReason = "";
        serverModVersion = "";
    }

    @Override
    public void onHello(Hello message) {
        if (handshake != HandshakeStatus.WAITING) {
            sessionReset.run();
        }
        serverModVersion = message.modVersion();
        ProtocolCheck check = message.check();
        send(ClientReady.current());
        if (check.compatible()) {
            handshake = HandshakeStatus.READY;
        } else {
            mismatch(check.reason());
        }
    }

    @Override
    public void onProtocolMismatch(ProtocolMismatch message) {
        mismatch(message.reason());
    }

    @Override
    public void onSyncSettings(SyncSettings message) {
        try {
            serverSettings = SyncedServerSettings.fromJson(JsonParser.parseString(message.json()).getAsJsonObject());
        } catch (JsonParseException | IllegalStateException e) {
            log.warn("Talkbox ignored unreadable server settings: " + e.getMessage());
        }
    }

    @Override
    public void onOpenConversation(OpenConversation message) {
        conversationOverCinematic = cinematic.isActive();
        conversation.open(message);
    }

    @Override
    public void onShowLine(ShowLine message) {
        conversation.showLine(message);
    }

    @Override
    public void onShowChoices(ShowChoices message) {
        conversation.showChoices(message);
    }

    @Override
    public void onRequestHandIn(RequestHandIn message) {
        conversation.requestHandIn(message);
    }

    @Override
    public void onRequestInput(RequestInput message) {
        conversation.requestInput(message);
    }

    @Override
    public void onCloseConversation(CloseConversation message) {
        if (trade.isOpen() && trade.sessionId().filter(message.sessionId()::equals).isPresent()) {
            trade.reset();
            platform.ui().closeTradeScreen();
        }
        conversationOverCinematic = false;
        conversation.close(message);
    }

    @Override
    public void onQuestDelta(QuestDelta message) {
        journal.apply(message);
    }

    @Override
    public void onItemsReceived(ItemsReceived message) {
        itemToasts.show(message);
    }

    @Override
    public void onOpenNpcPicker(OpenNpcPicker message) {
        if (!conversation().isActive()) {
            platform.ui().openNpcPicker(new NpcPickerModel(message.localized(platform::translate)));
        }
    }

    public Optional<QuickFixModel> quickFix() {
        return Optional.ofNullable(quickFix);
    }

    public boolean canEdit() {
        return handshake == HandshakeStatus.READY && serverSettings.editor();
    }

    public void editCurrent() {
        if (canEdit()) {
            send(new EditorOpen());
        }
    }

    public void closeEditor() {
        QuickFixModel open = quickFix;
        quickFix = null;
        if (open != null) {
            open.close();
            platform.ui().closeQuickFix();
        }
    }

    public void abandonEditor(QuickFixModel model) {
        if (quickFix == model && model != null) {
            quickFix = null;
            model.close();
        }
    }

    @Override
    public void onEditorOpened(EditorOpened message) {
        if (quickFix != null && quickFix.editor() == message.editor()) {
            quickFix.refresh(message);
            return;
        }
        if (message.refresh()) {
            return;
        }
        quickFix = new QuickFixModel(message, this::send);
        ConversationView view = conversation();
        if (view.choicesVisible() && view.selectedChoice() >= 0 && view.selectedChoice() < view.choices().size()) {
            quickFix.focusChoice(view.choices().get(view.selectedChoice()).key());
        }
        platform.ui().openQuickFix(quickFix);
    }

    @Override
    public void onEditorResult(EditorResult message) {
        if (quickFix != null && quickFix.editor() == message.editor()) {
            quickFix.accept(message);
        } else if (message.editor() == 0) {
            QuickFixModel.Message text = QuickFixModel.refusal(message);
            if (text != null) {
                String title = platform.translate("talkbox.editor.title", "Talkbox editor");
                String shown = platform.translate(text.key(), text.fallback());
                for (String argument : text.arguments()) {
                    shown = shown.replaceFirst("%s", Matcher.quoteReplacement(argument));
                }
                platform.ui().showToast(title, shown, null);
            }
        }
    }

    public void pickNpc(PickNpc pick) {
        send(pick);
    }

    @Override
    public void onShowToast(ShowToast message) {
        packToasts.show(message);
    }

    @Override
    public void onQuestRemoved(QuestRemoved message) {
        journal.remove(message.questId());
    }

    @Override
    public void onMarkerUpdate(MarkerUpdate message) {
        markers.apply(message);
    }

    @Override
    public void onNpcLook(NpcLookMessage message) {
        npcLooks.apply(message);
    }

    @Override
    public void onNpcFacing(NpcFacingMessage message) {
        facingTurns.accept(message.npc(), message.facing());
    }

    @Override
    public void onConversationPause(ConversationPause message) {
        conversation.pause(message);
    }

    @Override
    public void onConversationCast(ConversationCast message) {
        conversation.cast(message);
    }

    @Override
    public void onQuestWaypoints(QuestWaypointsMessage message) {
        waypoints.apply(message.localized(platform::translate));
    }

    @Override
    public void onDebugTrace(DebugTrace message) {
        if (message.isControl()) {
            debugEnabled = message.controlEnabled();
            if (!debugEnabled) {
                debugTraces.clear();
            }
            return;
        }
        debugEnabled = true;
        debugTraces.addLast(message.text());
        while (debugTraces.size() > MAX_DEBUG_TRACES) {
            debugTraces.removeFirst();
        }
        log.debug("Talkbox trace: " + message.text());
    }

    @Override
    public void onTradeOpen(TradeOpenMessage message) {
        trade.open(message.payload().localized(platform::translate));
        platform.ui().openTradeScreen();
    }

    @Override
    public void onTradeUpdate(TradeUpdateMessage message) {
        trade.update(message.payload().localized(platform::translate));
    }

    @Override
    public void onTradePurchaseResult(TradePurchaseResultMessage message) {
        trade.onResult(message.payload());
    }

    @Override
    public void onTradeClose(TradeCloseMessage message) {
        if (trade.onClose(message.payload())) {
            platform.ui().closeTradeScreen();
        }
    }

    @Override
    public void onTradeCatalog(TradeCatalogMessage message) {
        tradeCatalog.accept(message.payload());
    }

    @Override
    public void onSequenceStart(SequenceStartMessage message) {
        conversationOverCinematic = false;
        cinematic.onStart(message.payload());
    }

    @Override
    public void onSequenceCues(SequenceCuesMessage message) {
        cinematic.onCues(message.payload().localized(platform::translate));
    }

    @Override
    public void onSequenceEnd(SequenceEndMessage message) {
        cinematic.onEnd(message.payload());
        music.stop(ClientMusic.Channel.SEQUENCE, SEQUENCE_MUSIC_END_FADE_TICKS);
    }

    @Override
    public void onSequenceMusic(SequenceMusicMessage message) {
        SequenceMusic cue = message.payload();
        if (cue.mode() == SequenceEnums.MusicMode.PLAY) {
            music.play(ClientMusic.Channel.SEQUENCE, cue.track(), cue.volume() * (float) preferences.current().musicVolume(),
                    cue.fadeTicks());
            return;
        }
        if (cue.track() != null && !music.track(ClientMusic.Channel.SEQUENCE).map(cue.track()::equals).orElse(false)) {
            return;
        }
        int fade = cue.mode() == SequenceEnums.MusicMode.FADE && cue.fadeTicks() == 0 ? SEQUENCE_MUSIC_END_FADE_TICKS : cue.fadeTicks();
        music.stop(ClientMusic.Channel.SEQUENCE, fade);
    }

    public ClientMusic music() {
        return music;
    }

    @Override
    public void onBarkShow(BarkShowMessage message) {
        barks.accept(message.payload(), platform.nowMillis());
    }

    @Override
    public void onBarkClear(BarkClearMessage message) {
        barks.accept(message.payload(), platform.nowMillis());
    }

    @Override
    public void onNpcGesture(NpcGestureMessage message) {
        gestures.accept(message, platform.nowMillis());
    }

    @Override
    public void onNpcEmote(NpcEmoteMessage message) {
        emotes.accept(message, platform.nowMillis());
    }

    @Override
    public void onRelationshipSync(RelationshipSyncMessage message) {
        journal.applyRelationships(message.payload());
    }

    private void sendSequence(SequencePayload payload) {
        if (payload instanceof SequenceSkipRequest skip) {
            send(new SequenceSkipRequestMessage(skip));
        } else if (payload instanceof SequenceInput input) {
            send(new SequenceInputMessage(input));
        }
    }

    private void mismatch(String reason) {
        handshake = HandshakeStatus.MISMATCH;
        mismatchReason = reason;
        log.warn(reason);
        String title = platform.translate(MISMATCH_TITLE_KEY, MISMATCH_TITLE);
        platform.ui().showToast(title == null ? MISMATCH_TITLE : title, reason, null);
    }

    private void send(ServerboundMessage message) {
        try {
            platform.send(codec.encodeServerbound(message));
        } catch (IllegalArgumentException e) {
            log.error("Talkbox could not encode " + message.getClass().getSimpleName(), e);
        }
    }
}
