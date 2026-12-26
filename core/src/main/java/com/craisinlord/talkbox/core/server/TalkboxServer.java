package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.watch.DatapackPatch;
import com.craisinlord.talkbox.core.bark.BarkTrigger;
import com.craisinlord.talkbox.core.behavior.server.NpcDirector;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.config.PackConfigLoader;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.PositionRefs;
import com.craisinlord.talkbox.core.load.ContentDiff;
import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.net.frame.ClientboundSender;
import com.craisinlord.talkbox.core.net.frame.FrameCodec;
import com.craisinlord.talkbox.core.net.message.CloseReason;
import com.craisinlord.talkbox.core.net.message.ProtocolMismatch;
import com.craisinlord.talkbox.core.net.message.ShowToast;
import com.craisinlord.talkbox.core.net.server.DispatchResult;
import com.craisinlord.talkbox.core.net.server.DispatchStatus;
import com.craisinlord.talkbox.core.net.server.RateLimiter;
import com.craisinlord.talkbox.core.net.server.SequenceGuard;
import com.craisinlord.talkbox.core.net.server.ServerboundDispatcher;
import com.craisinlord.talkbox.core.npc.AutoBinds;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.engine.PlayerQuests;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.relationship.server.Relationships;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.StartResult;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.state.ObservedVariables;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.behavior.server.BehaviorMemory;
import com.craisinlord.talkbox.core.npc.NpcDamageRule;
import com.craisinlord.talkbox.core.respawn.NpcDeath;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.state.Variables;
import com.craisinlord.talkbox.core.state.persist.TalkboxStorage;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import com.craisinlord.talkbox.core.state.store.GlobalState;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import com.craisinlord.talkbox.core.state.store.ScopedVariables;
import com.craisinlord.talkbox.core.state.store.StateLimits;
import com.craisinlord.talkbox.core.trigger.server.ItemUse;
import com.craisinlord.talkbox.core.trigger.server.ItemUseResult;
import com.craisinlord.talkbox.core.wand.WandTarget;
import java.nio.file.Path;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.village.VillageLink;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;

public final class TalkboxServer {
    public static final String CONFIG_FOLDER = "talkbox";
    public static final String CONFIG_FILE = "talkbox.json";
    public static final int POLL_INTERVAL_TICKS = 20;
    public static final int MARKER_REFRESH_TICKS = 100;
    public static final int SAVE_INTERVAL_TICKS = 6_000;
    private static final UUID WORLD_PLAYER = new UUID(0L, 0L);
    private static final int MAX_LOGGED_PROBLEMS = 50;

    private final ServerPlatform platform;
    private final ServerOptions options;
    private final SequenceGuard guard = new SequenceGuard();
    private final ServerboundDispatcher dispatcher;
    private final Outbound outbound;
    private final Set<UUID> debugging = new HashSet<>();
    private final Set<UUID> leaving = new HashSet<>();
    private final Reactions reactions;
    private final PlayerLifecycle players;
    private final ServerSessions sessions;
    private final MarkerService markers;
    private final ProximityService proximity;
    private final ServerCommands commands;
    private final NpcPresenter presenter;
    private final NpcViews npcViews;
    private final QuestWaypointBridge waypoints;
    private final TradeBridge trades;
    private final SequenceBridge sequences;
    private final BarkBridge barks;
    private final StartQueue startQueue;
    private final BehaviorBridge behaviors;
    private final TriggerBridge triggers;
    private final RelationshipBridge relationships;
    private final ResumeService resumes;
    private final CriteriaBridge criteria;
    private final OrphanNotices orphans;
    private final ItemNotices itemNotices;
    private final WandBridge wands;
    private final DevWatchBridge devWatch;
    private final AuthoringAccess authoring;
    private final EditorService editorService;
    private final EditorBridge editor;
    private final EditorPage editorPage;
    private final RespawnService respawns;
    private final BattleBridge battles;
    private final BuildBridge builds;
    private final VillageBridge villages;
    private final TeamBridge teams;
    private final List<ServerService> services;
    private final GlobalState detachedGlobal = new GlobalState();
    private PackConfig config;
    private ServerContent content = ServerContent.EMPTY;
    private Map<String, Map<TbId, String>> lastDatapackJson = Map.of();
    private TalkboxStorage storage;
    private OnlinePlayer worldPlayer;
    private boolean started;
    private long ticks;

    public TalkboxServer(ServerPlatform platform) {
        this(platform, ServerOptions.defaults(ServerOptions.UNKNOWN_VERSION));
    }

    public TalkboxServer(ServerPlatform platform, ServerOptions options) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.options = Objects.requireNonNull(options, "options");
        this.reactions = new Reactions(platform.log());
        TalkboxBootstrap.init();
        FrameCodec codec = FrameCodec.standard();
        this.players = new PlayerLifecycle(this);
        this.outbound = new Outbound(platform, new ClientboundSender(codec), guard, players::isConnected);
        this.resumes = new ResumeService(this);
        this.criteria = new CriteriaBridge(this);
        this.orphans = new OrphanNotices(this);
        this.itemNotices = new ItemNotices(this);
        this.wands = new WandBridge(this);
        this.sessions = new ServerSessions(this);
        this.trades = new TradeBridge(this, sessions);
        this.sequences = new SequenceBridge(this, sessions);
        this.barks = new BarkBridge(this, sessions);
        this.startQueue = new StartQueue(this, sessions);
        this.behaviors = new BehaviorBridge(this, sessions);
        this.triggers = new TriggerBridge(this);
        this.relationships = new RelationshipBridge(this);
        this.dispatcher = new ServerboundDispatcher(codec, new RateLimiter(options.rateLimits(), options.clockMillis()), guard,
                new ServerInbound(this, sessions));
        this.markers = new MarkerService(this);
        this.proximity = new ProximityService(this, sessions);
        this.commands = new ServerCommands(this, sessions);
        this.presenter = new NpcPresenter(this);
        this.npcViews = new NpcViews(this, sessions);
        this.waypoints = new QuestWaypointBridge(this, presenter::known);
        this.devWatch = new DevWatchBridge(this);
        this.authoring = new AuthoringAccess(this);
        this.editorService = new EditorService(this);
        this.editor = new EditorBridge(this, editorService);
        this.editorPage = new EditorPage(this, editorService);
        this.respawns = new RespawnService(this);
        this.battles = new BattleBridge(this);
        this.builds = new BuildBridge(this);
        this.villages = new VillageBridge(this);
        this.teams = new TeamBridge(this);
        this.services = List.of(sequences, sessions, trades, barks, behaviors, respawns, triggers, relationships, startQueue, criteria, itemNotices,
                wands, editorService, editor, editorPage, players, presenter, npcViews, orphans, battles, builds, villages, teams);
    }

    public void start() {
        if (started) {
            return;
        }
        TalkboxBootstrap.init();
        ensureConfig();
        StateLimits limits = new StateLimits(Math.max(1, config.limits().maxSeenRefs()), Math.max(1, config.limits().maxTakenChoices()),
                Math.max(1, config.limits().maxNodeVisits()));
        TalkboxStorage.Builder builder = TalkboxStorage.builder(platform.worldDataRoot())
                .limits(limits)
                .listener(event -> {
                    if (event.type().isProblem()) {
                        platform.log().warn("Talkbox storage: " + event.describe());
                    } else {
                        platform.log().info("Talkbox storage: " + event.describe());
                    }
                });
        if (options.ioExecutor() != null) {
            builder.executor(options.ioExecutor());
        }
        storage = builder.open();
        worldPlayer = null;
        ticks = 0;
        started = true;
        RunningServer.bind(this);
        AddonErrors.setLog(platform.log());
        devWatch.start();
    }

    public void stop() {
        if (!started) {
            return;
        }
        guarded("stop of the dev watcher", devWatch::stop);
        settleCutscenes(players.players().stream().map(OnlinePlayer::id).toList());
        guarded("stop of the server binding", () -> RunningServer.unbind(this));
        guarded("stop of conversations", () -> sessions.endAll(CloseReason.FINISHED, "Server stopping"));
        reactions.clear();
        each("stop", ServerService::stop);
        guarded("stop of players", () -> players.stop(storage));
        guarded("stop of storage", storage::close);
        storage = null;
        worldPlayer = null;
        started = false;
    }

    private boolean guarded(String what, Runnable step) {
        try {
            step.run();
            return true;
        } catch (RuntimeException e) {
            platform.log().error("Talkbox " + what + " failed", e);
            return false;
        }
    }

    private void each(String what, Consumer<ServerService> step) {
        for (ServerService service : services) {
            guarded(what + " of " + service.serviceName(), () -> step.accept(service));
        }
    }

    public VillageBridge villages() {
        return villages;
    }

    Collection<OnlinePlayer> onlineStates() {
        return players.players();
    }

    public BuildBridge builds() {
        return builds;
    }

    public BattleBridge battles() {
        return battles;
    }

    public boolean isStarted() {
        return started;
    }

    public void onWorldSave() {
        if (started) {
            respawns.worldSaved();
            storage.saveDirty();
        }
    }

    public void tick() {
        if (!started) {
            return;
        }
        ticks++;
        reactions.tick();
        guarded("conversation tick", () -> {
            sessions.worldRan();
            sessions.endDamaged();
        });
        guarded("conversation tick", sessions.manager()::tick);
        guarded("sequence tick", () -> reactions.looseTurn(() -> sequences.service().tick()));
        guarded("behavior tick", () -> reactions.looseTurn(behaviors::tick));
        guarded("battle tick", () -> reactions.looseTurn(battles::tick));
        guarded("team tick", teams::tick);
        guarded("village tick", villages::tick);
        guarded("build tick", builds::tick);
        guarded("trigger tick", triggers::tick);
        guarded("start queue tick", startQueue::tick);
        if (ticks % RespawnService.CHECK_TICKS == 0) {
            guarded("respawn tick", respawns::tick);
        }
        pollPlayers();
        guarded("range check", () -> sessions.checkRanges(player -> due(player, POLL_INTERVAL_TICKS)));
        for (OnlinePlayer player : players.players()) {
            if (due(player.id(), MARKER_REFRESH_TICKS)) {
                player.markMarkersDirty();
            }
        }
        guarded("NPC look refresh", () -> presenter.refreshDue(ticks, MARKER_REFRESH_TICKS));
        syncPlayers();
        saveDue();
        if (ticks % EditorBridge.CHECK_TICKS == 0) {
            guarded("editor", editor::tick);
        }
        guarded("dev watcher", () -> devWatch.tick(options.clockMillis().getAsLong()));
    }

    public void tickPaused() {
        if (!started) {
            return;
        }
        guarded("criteria", criteria::flush);
        guarded("item notices", itemNotices::flush);
        guarded("dev watcher", () -> devWatch.tick(options.clockMillis().getAsLong()));
        if (sessions.manager().activeCount() == 0) {
            return;
        }
        ticks++;
        reactions.tick();
        guarded("conversation tick", sessions.manager()::tickPaused);
        guarded("NPC facing", sessions::facePlayers);
        pollPlayers();
        syncPlayers();
        saveDue();
    }

    private boolean due(UUID player, int interval) {
        return Math.floorMod(ticks + player.hashCode(), (long) interval) == 0;
    }

    long ticks() {
        return ticks;
    }

    private void pollPlayers() {
        for (OnlinePlayer player : new ArrayList<>(players.players())) {
            if (due(player.id(), POLL_INTERVAL_TICKS)) {
                guarded("quest poll for " + player.id(), () -> {
                    player.quests().poll();
                    player.markWaypointsDirty();
                    if (due(player.id(), QuestWaypointBridge.TIMER_RESYNC_TICKS)) {
                        waypoints.resyncTimers(player);
                    }
                });
            }
        }
    }

    private void syncPlayers() {
        for (OnlinePlayer player : new ArrayList<>(players.players())) {
            if (player.markersDue(ticks)) {
                guarded("marker update for " + player.id(), () -> {
                    npcViews.markDirty(player.id());
                    markers.update(player);
                });
            }
            if (player.takeWaypointsDirty()) {
                guarded("quest waypoints for " + player.id(), () -> waypoints.update(player));
            }
        }
        guarded("relationship sync", relationships::flush);
        guarded("NPC view update", () -> npcViews.flush(player -> due(player, POLL_INTERVAL_TICKS)));
        guarded("criteria", criteria::flush);
        guarded("item notices", itemNotices::flush);
    }

    private void saveDue() {
        for (OnlinePlayer player : new ArrayList<>(players.players())) {
            if (due(player.id(), SAVE_INTERVAL_TICKS)) {
                guarded("save of " + player.id(), () -> storage.savePlayer(player.id()));
            }
        }
        if (ticks % SAVE_INTERVAL_TICKS == 0) {
            guarded("save of shared state", storage::saveShared);
        }
    }

    public void onPlayerJoin(UUID player) {
        Objects.requireNonNull(player, "player");
        if (!started) {
            platform.log().warn("Talkbox ignored the join of " + player + " because the server is not started");
            return;
        }
        dispatcher.forget(player);
        players.join(player, storage);
    }

    boolean isLeaving(UUID player) {
        return leaving.contains(player);
    }

    private void settleCutscenes(Collection<UUID> players) {
        leaving.addAll(players);
        try {
            for (UUID player : players) {
                try {
                    sequences.settle(player);
                    triggers.service().keepWaiting(player, startQueue.waitingForCalm(player));
                } catch (RuntimeException | LinkageError | StackOverflowError e) {
                    platform.log().error("Talkbox could not settle the cutscene of " + player, e);
                }
            }
        } finally {
            leaving.removeAll(players);
        }
    }

    public void onPlayerLeave(UUID player) {
        if (started) {
            settleCutscenes(List.of(player));
        }
        guarded("criteria", () -> criteria.playerLeaving(player));
        OnlinePlayer removed = players.leave(player);
        debugging.remove(player);
        each("leave of " + player + " in", service -> service.playerLeft(player));
        dispatcher.forget(player);
        if (removed != null && started) {
            storage.unloadPlayer(player);
        }
    }

    public DispatchResult onPayload(UUID player, byte[] payload) {
        DispatchResult result = dispatcher.dispatch(player, payload);
        if (result.status() == DispatchStatus.PROTOCOL_MISMATCH) {
            outbound.send(player, new ProtocolMismatch(Texts.clip(result.detail(), 512)));
        } else if (result.status() == DispatchStatus.HANDLER_FAILED) {
            platform.log().error("Talkbox failed to handle a message from " + player, result.error().orElse(null));
        } else if (!result.accepted()) {
            platform.log().debug("Talkbox dropped a message from " + player + ": " + result);
        }
        return result;
    }

    public boolean onInteract(UUID player, NpcHandle handle) {
        OnlinePlayer state = players.get(player).orElse(null);
        if (state == null || !players.isReady(player) || handle == null) {
            return false;
        }
        if (battles.blocksInteraction(handle)) {
            return false;
        }
        if (battles.revive(player, handle)) {
            return true;
        }
        Optional<NpcDefinition> found = content.content().npc(handle.npc());
        if (found.isEmpty()) {
            return orphans.interact(player, handle);
        }
        NpcDefinition npc = found.get();
        presenter.track(handle);
        NpcPresentation presentation = NpcPresentation.of(npc, context(player, npc.id(), handle, new HashMap<>(), random()));
        if (!presentation.visible() || presentation.dialogue() == null) {
            return false;
        }
        if (handle.kind() != NpcHandle.Kind.VIRTUAL && !(platform.distanceTo(player, handle) <= npc.behavior().interactionRange())) {
            return false;
        }
        StartResult result = sessions.start(player, handle, npc, presentation.dialogue(), null, TriggerKind.INTERACT);
        if (result instanceof StartResult.Failed failed) {
            platform.log().debug("Talkbox could not start " + npc.id() + " for " + player + ": " + failed.failure() + " " + failed.detail());
            return false;
        }
        return true;
    }

    public void onNpcEscaped(NpcHandle handle, UUID player) {
        if (started && handle != null && handle.kind() == NpcHandle.Kind.ENTITY) {
            guarded("npc escape", () -> battles.escaped(handle, player));
        }
    }

    public void onNearbyNpcs(UUID player, Collection<NpcHandle> handles) {
        OnlinePlayer state = players.get(player).orElse(null);
        if (state == null) {
            return;
        }
        List<NpcHandle> list = handles == null ? List.of() : respawns.seen(List.copyOf(handles));
        List<NpcHandle> added = state.rememberNearby(list);
        list.forEach(presenter::track);
        npcViews.nearby(player, list);
        behaviors.seen(battles.seen(list));
        proximity.update(state, list);
        if (!state.markersDirty()) {
            markers.update(state, added);
        } else if (state.markersDue(ticks)) {
            markers.update(state);
        }
        if (players.isReady(player)) {
            orphans.nearby(player, list);
            barks.nearby(player, list);
        }
    }

    public NpcDamageRule damageRule(TbId npc) {
        return started && npc != null ? content.content().npc(npc).map(NpcDamageRule::of).orElse(NpcDamageRule.NONE) : NpcDamageRule.NONE;
    }

    public void onNpcHurt(UUID player, NpcHandle npc) {
        if (player != null && npc != null && isOnline(player)) {
            barks.fire(new BarkTrigger.Hit(npc, player));
        }
    }

    public boolean showToast(UUID player, String titleKeyOrText, String subtitleKeyOrText, TbId icon) {
        if (!started || player == null || titleKeyOrText == null || !players.isReady(player)) {
            return false;
        }
        String subtitle = subtitleKeyOrText == null || subtitleKeyOrText.isEmpty() ? null : Texts.clip(subtitleKeyOrText, ShowToast.MAX_TEXT_CHARS);
        return outbound.send(player, new ShowToast(Texts.clip(titleKeyOrText, ShowToast.MAX_TEXT_CHARS), subtitle, icon));
    }

    public int showGesture(NpcHandle npc, String gesture, int ticks) {
        if (!started) {
            return 0;
        }
        return EmoteBroadcast.gesture(platform, outbound, players.readyIds(), npcViews::canSee, npc, gesture, ticks);
    }

    public int showEmote(NpcHandle npc, String emote, int ticks) {
        if (!started) {
            return 0;
        }
        return EmoteBroadcast.send(platform, outbound, players.readyIds(), npcViews::canSee, npc, emote, ticks);
    }

    public boolean hidesNpcs() {
        return started && npcViews.hidesAny();
    }

    public boolean hidesNpc(UUID player, NpcHandle handle) {
        return started && player != null && handle != null && npcViews.hides(player, handle);
    }

    public void onNpcTracked(UUID player, NpcHandle handle) {
        if (started && player != null && handle != null) {
            npcViews.startTracking(player, handle);
        }
    }

    public void onNpcUntracked(UUID player, String entityUuid) {
        if (started && player != null && entityUuid != null) {
            npcViews.stopTracking(player, entityUuid);
        }
    }

    public void onItemDropped(UUID player, TbId item, Set<TbId> tags) {
        if (player != null && item != null && isOnline(player)) {
            barks.fire(new BarkTrigger.ItemNearby(null, player, item, tags, true));
        }
    }

    public boolean postBarkEvent(UUID player, NpcHandle npcOrNull, TbId event) {
        if (player == null || event == null || !isOnline(player)) {
            return false;
        }
        return barks.fire(new BarkTrigger.Custom(player, npcOrNull, event));
    }

    public boolean postAddonBark(UUID player, TbId npcOrNull, TbId type, Object payload) {
        return started && player != null && type != null && isOnline(player)
                && barks.fire(new BarkTrigger.Addon(player, npcOrNull, type, payload));
    }

    public boolean showWaypoint(UUID player, TbId id, String label, TbId dimension, double x, double y, double z) {
        return showWaypoint(player, AddonWaypoint.at(id, label, dimension, x, y, z));
    }

    public boolean showNpcWaypoint(UUID player, TbId id, String label, TbId npc) {
        return showWaypoint(player, AddonWaypoint.npc(id, label, npc));
    }

    private boolean showWaypoint(UUID player, AddonWaypoint waypoint) {
        return started && online(player).map(online -> waypoints.show(online, waypoint)).orElse(false);
    }

    public boolean hideWaypoint(UUID player, TbId id) {
        return started && online(player).map(online -> waypoints.hide(online, id)).orElse(false);
    }

    public boolean playSequence(UUID player, TbId sequence) {
        boolean inConversation = sequences.service().active(player).map(run -> run.sessionId() != null).orElse(false);
        return !inConversation && startSequence(player, sequence).isPresent();
    }

    public boolean finishSequence(UUID player) {
        boolean[] finished = {false};
        if (started && player != null) {
            reactions.looseTurn(() -> finished[0] = sequences.service().finishNow(player));
        }
        return finished[0];
    }

    public Optional<TbId> currentSequence(UUID player) {
        return started && player != null ? sequences.service().active(player).map(run -> run.timeline().id()) : Optional.empty();
    }

    public boolean postSequenceEvent(UUID player, TbId event) {
        boolean[] matched = {false};
        if (player != null && event != null) {
            reactions.looseTurn(() -> matched[0] = sequences.service().notifyEvent(player, event));
        }
        return matched[0];
    }

    public Optional<UUID> startSequence(UUID player, TbId sequence) {
        if (!started || player == null || sequence == null) {
            return Optional.empty();
        }
        List<UUID> started = new ArrayList<>(1);
        reactions.looseTurn(() -> sequences.standalone(player, sequence).ifPresent(started::add));
        return started.stream().findFirst();
    }

    public Optional<UUID> startSequenceFrom(UUID player, TbId sequence, String track, int step) {
        if (!started || player == null || sequence == null || track == null || step < 0) {
            return Optional.empty();
        }
        List<UUID> started = new ArrayList<>(1);
        reactions.looseTurn(() -> sequences.standaloneFrom(player, sequence, track, step).ifPresent(started::add));
        return started.stream().findFirst();
    }

    public Optional<NpcPresentation> presentation(UUID player, NpcHandle handle) {
        OnlinePlayer state = players.get(player).orElse(null);
        Optional<NpcDefinition> npc = handle == null ? Optional.empty() : content.content().npc(handle.npc());
        if (state == null || npc.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(NpcPresentation.of(npc.get(), context(player, npc.get().id(), handle, new HashMap<>(), random())));
    }

    public boolean isNpcVisible(UUID player, NpcHandle handle) {
        return presentation(player, handle).map(NpcPresentation::visible).orElse(false);
    }

    public ReloadReport onContentReload(Map<String, Map<TbId, String>> jsonByCategory) {
        TalkboxBootstrap.init();
        ensureConfig();
        Map<String, Map<TbId, String>> copy = Map.of();
        ContentReloader.Result result;
        try {
            copy = DatapackPatch.copy(jsonByCategory);
            result = ContentReloader.load(copy, config, platform.gameDirectory());
        } catch (RuntimeException e) {
            result = new ContentReloader.Result(ReloadReport.failed(e.getClass().getSimpleName() + ": " + e.getMessage(), List.of()), null);
        }
        ReloadReport report = result.report();
        if (report.success()) {
            lastDatapackJson = copy;
        }
        if (!report.success()) {
            platform.log().warn(report.summary());
            return report;
        }
        AddonErrors.resetServer();
        ContentDiff diff = ContentDiff.between(content.content(), result.content().content());
        content = result.content();
        worldPlayer = null;
        RunningContent[] running = {RunningContent.NONE};
        reactions.turn(() -> {
            running[0] = carryOver(diff);
            each("content reload", service -> service.contentReloaded(content.content()));
        });
        report = report.withRunning(running[0]);
        logReport(report);
        return report;
    }

    private RunningContent carryOver(ContentDiff diff) {
        int openTrades = trades.openCount();
        int playing = sequences.service().playing();
        RunningContent.Counts[] counts = {RunningContent.Counts.NONE, RunningContent.Counts.NONE, RunningContent.Counts.NONE};
        guarded("carrying over of conversations", () -> counts[0] = sessions.reload(diff));
        guarded("carrying over of cutscenes", () -> counts[1] = sequences.reload(diff));
        guarded("carrying over of trades", () -> counts[2] = trades.reload(diff));
        return new RunningContent(counts[0], counts[2].outOf(openTrades), counts[1].outOf(playing));
    }

    public AutoBinds autoBinds() {
        return started ? content.autoBinds() : AutoBinds.EMPTY;
    }

    public void onEntityBindingChanged(String entityUuid, TbId npcOrNull) {
        if (entityUuid == null) {
            return;
        }
        if (npcOrNull == null) {
            npcChanged(NpcChange.unbound(entityUuid));
            return;
        }
        npcChanged(NpcChange.bound(platform.resolveNpc(entityUuid)
                .filter(found -> found.npc().equals(npcOrNull))
                .orElse(NpcHandle.entity(npcOrNull, entityUuid, -1))));
    }

    void npcChanged(NpcChange change) {
        each("NPC change", service -> service.npcChanged(change));
        if (change.kind() != NpcChange.Kind.REMOVED) {
            players.players().forEach(OnlinePlayer::markMarkersDirty);
        }
    }

    public void onNpcDied(NpcDeath death) {
        if (death == null || !started) {
            return;
        }
        String entity = death.npc().handle();
        presenter.forgetHandle(entity);
        boolean returns = !battles.isCopy(entity) && respawns.died(death, presenter.known());
        npcChanged(NpcChange.died(entity, returns));
        respawns.announceDeath(death);
    }

    public boolean keepsEquipment(TbId npc, String entityUuid, boolean deliberate) {
        return started && npc != null && entityUuid != null && respawns.keepsEquipment(npc, entityUuid, deliberate);
    }

    public boolean isNpcAlive(TbId npc) {
        return respawns.isAlive(npc, presenter::tracks);
    }

    Optional<BehaviorMemory.Entry> behaviorDied(String entityUuid) {
        return behaviors.died(entityUuid);
    }

    void behaviorForgotten(String entityUuid) {
        behaviors.forget(entityUuid);
    }

    void npcReturned() {
        players.players().forEach(OnlinePlayer::markMarkersDirty);
    }

    public void onNpcRemoved(String entityUuid) {
        if (entityUuid != null && started) {
            npcChanged(NpcChange.removed(entityUuid));
        }
    }

    public boolean postQuestEvent(UUID player, QuestEvent event) {
        OnlinePlayer state = players.get(player).orElse(null);
        if (state == null || event == null) {
            return false;
        }
        triggers.onQuestEvent(player, event);
        try {
            return state.quests().post(event);
        } catch (RuntimeException e) {
            platform.log().error("Talkbox quest event " + event + " failed for " + player, e);
            return false;
        }
    }

    public boolean watchesInventory(UUID player) {
        OnlinePlayer state = players.get(player).orElse(null);
        return state != null && state.quests().hasActive();
    }

    public ItemUseResult onItemUse(UUID player, ItemUse use) {
        if (!started || player == null || use == null || !players.isReady(player)) {
            return ItemUseResult.PASS;
        }
        return triggers.onItemUse(player, use);
    }

    public void onPlayerDied(UUID player, TbId damageType, Set<TbId> damageTags, TbId killerType, Set<TbId> killerTags) {
        if (started && player != null && isOnline(player)) {
            triggers.onDied(player, damageType, damageTags, killerType, killerTags);
        }
    }

    public void onPlayerDamaged(UUID player) {
        if (started && player != null) {
            startQueue.hurt(player);
            sessions.damaged(player);
        }
    }

    public void onPlayerRespawned(UUID player) {
        if (started && player != null && isOnline(player)) {
            triggers.onRespawned(player);
        }
    }

    public void onPlayerSleep(UUID player, boolean sleeping, boolean morning) {
        if (started && player != null && isOnline(player)) {
            triggers.onSleep(player, sleeping, morning);
        }
    }

    public boolean postTriggerEvent(UUID player, TbId event) {
        return started && player != null && event != null && isOnline(player) && triggers.postCustom(player, event);
    }

    public boolean postEvent(UUID player, TbId event) {
        boolean quest = started && postCustomQuestEvent(player, null, event, 1);
        return postTriggerEvent(player, event) || quest;
    }

    public boolean postAddonTrigger(UUID player, TbId type, Object payload) {
        return started && player != null && type != null && isOnline(player) && triggers.postAddon(player, type, payload);
    }

    public boolean answerNode(UUID player, String link) {
        return started && player != null && link != null
                && sessions.manager().session(player).map(session -> session.answerNode(link)).orElse(false);
    }

    public boolean fireTrigger(UUID player, TbId set, String id, boolean force) {
        return started && player != null && isOnline(player) && triggers.fire(player, set, id, force);
    }

    public Optional<QuestState> questState(UUID player, TbId quest) {
        return online(player).map(p -> p.quests().state(quest));
    }

    public int questCompletions(UUID player, TbId quest) {
        return online(player).map(p -> p.quests().timesCompleted(quest)).orElse(0);
    }

    public Optional<Double> affinity(UUID player, TbId npc) {
        return started && npc != null ? relationships.affinity(player, npc) : Optional.empty();
    }

    public boolean addAffinity(UUID player, TbId npc, double amount) {
        return started && relationships.addAffinity(player, npc, amount);
    }

    public Optional<Double> reputation(UUID player, TbId faction) {
        return started && faction != null ? relationships.reputation(player, faction) : Optional.empty();
    }

    public boolean addReputation(UUID player, TbId faction, double amount) {
        return started && faction != null && relationships.addReputation(player, faction, amount);
    }

    public Optional<Value> variable(UUID player, TbId npc, String reference) {
        OnlinePlayer state = players.get(player).orElse(null);
        VariableRef ref = externalRef(reference, npc);
        if (state == null || ref == null || storage == null) {
            return Optional.empty();
        }
        return variables(state, npc).find(ref);
    }

    public boolean whenLoaded(UUID player, Runnable task) {
        return started && player != null && players.whenLoaded(player, task);
    }

    public boolean setVariable(UUID player, TbId npc, String reference, Value value) {
        OnlinePlayer state = players.get(player).orElse(null);
        VariableRef ref = externalRef(reference, npc);
        if (state == null || ref == null || storage == null) {
            return false;
        }
        Variables variables = observed(state, npc, variables(state, npc));
        if (value == null) {
            variables.remove(ref);
        } else {
            variables.set(ref, value);
        }
        state.state().markDirty();
        state.markMarkersDirty();
        return true;
    }

    public void refreshMarkers(UUID player) {
        if (player == null) {
            players.players().forEach(OnlinePlayer::markMarkersDirty);
            return;
        }
        players.get(player).ifPresent(OnlinePlayer::markMarkersDirty);
    }

    public boolean postCustomQuestEvent(UUID player, TbId quest, TbId key, int amount) {
        return key != null && amount > 0 && postQuestEvent(player, new QuestEvent.Custom(quest, key, amount));
    }

    private ScopedVariables variables(OnlinePlayer player, TbId npc) {
        Map<String, Value> session = new HashMap<>();
        return (npc == null
                ? ScopedVariables.forPlayer(player.state(), storage.global(), session)
                : ScopedVariables.forNpc(player.state(), storage.global(), npc, session)).withVillage(villages.link(player, null));
    }

    boolean setShared(VariableRef ref, Village village, Value valueOrNull) {
        if (storage == null || ref.scope() == VariableScope.VILLAGE && village == null) {
            return false;
        }
        OnlinePlayer world = worldPlayer();
        Variables variables = observed(world, null, variables(world, null, new HashMap<>(), VillageLink.of(village)));
        if (valueOrNull == null) {
            variables.remove(ref);
        } else {
            variables.set(ref, valueOrNull);
        }
        return true;
    }

    private static VariableRef externalRef(String reference, TbId npc) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        try {
            VariableRef ref = VariableRef.parse(reference.trim(), VariableScope.PLAYER);
            if (ref.scope() == VariableScope.SESSION || ref.scope() == VariableScope.NPC && npc == null) {
                return null;
            }
            return ref;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean startDialogue(UUID player, TbId dialogue, String node) {
        return started && player != null && dialogue != null && commands.startOne(player, dialogue, node);
    }

    public boolean openNpcPicker(UUID player, WandTarget target, String label, TbId current) {
        return started && wands.open(player, target, label, current);
    }

    WandBridge wands() {
        return wands;
    }

    public boolean isDevWatching() {
        return devWatch.running();
    }

    AuthoringAccess authoring() {
        return authoring;
    }

    Map<String, Map<TbId, String>> datapackJson() {
        return lastDatapackJson;
    }

    EditorService editorService() {
        return editorService;
    }

    EditorBridge editor() {
        return editor;
    }

    EditorPage editorPage() {
        return editorPage;
    }

    public List<String> openEditorPage(UUID player) {
        return editorPage.open(player);
    }

    public List<String> editNode(UUID player, TbId dialogue, String node) {
        return editor.openNode(player, dialogue, node);
    }

    public List<String> editCurrent(UUID player) {
        return editor.openCurrent(player);
    }

    DevWatchBridge devWatchBridge() {
        return devWatch;
    }

    public Optional<TbId> blockBinding(String handle) {
        if (!started) {
            return Optional.empty();
        }
        return BlockHandles.parse(handle).flatMap(location -> storage.world().binding(location));
    }

    public Map<BlockLocation, TbId> blockBindingsNear(TbId dimension, double x, double y, double z, double radius) {
        return started ? storage.world().bindingsNear(dimension, x, y, z, radius) : Map.of();
    }

    public Collection<TbId> knownIds(String category) {
        return List.copyOf(content.content().ids(category));
    }

    public Optional<ConversationSession> sessionOf(UUID player) {
        return sessions.manager().session(player);
    }

    public PackConfig config() {
        ensureConfig();
        return config;
    }

    public ServerContent content() {
        return content;
    }

    public boolean onServerThread() {
        return platform.onServerThread();
    }

    public boolean isReady(UUID player) {
        return players.isReady(player);
    }

    public boolean isDebugging(UUID player) {
        return debugging.contains(player);
    }

    ServerPlatform platform() {
        return platform;
    }

    ServerOptions options() {
        return options;
    }

    Outbound outbound() {
        return outbound;
    }

    TradeBridge trades() {
        return trades;
    }

    SequenceBridge sequences() {
        return sequences;
    }

    BarkBridge barks() {
        return barks;
    }

    TalkboxStorage storage() {
        requireStarted();
        return storage;
    }

    TalkboxStorage currentStorage() {
        return storage;
    }

    ServerSessions sessions() {
        return sessions;
    }

    MarkerService markers() {
        return markers;
    }

    TriggerBridge triggers() {
        return triggers;
    }

    ResumeService resumes() {
        return resumes;
    }

    CriteriaBridge criteria() {
        return criteria;
    }

    TeamBridge teams() {
        return teams;
    }

    RelationshipBridge relationships() {
        return relationships;
    }

    List<UUID> readyIds() {
        return players.readyIds();
    }

    List<UUID> readyPlayers() {
        return players.readyPlayers();
    }

    NpcViews npcViews() {
        return npcViews;
    }

    Optional<OnlinePlayer> online(UUID player) {
        return players.get(player);
    }

    private boolean isOnline(UUID player) {
        return players.get(player).isPresent();
    }

    OnlinePlayer requireOnline(UUID player) {
        OnlinePlayer state = players.get(player).orElse(null);
        if (state == null) {
            throw new IllegalStateException("Player " + player + " has no loaded Talkbox state");
        }
        return state;
    }

    String playerName(UUID player) {
        return platform.playerName(player).orElse(player.toString());
    }

    ActionContext context(UUID player, TbId npc, NpcHandle handle, Map<String, Value> session, RandomGenerator random) {
        return context(requireOnline(player), npc, handle, session, random, true);
    }

    ActionContext worldContext(NpcHandle handle, RandomGenerator random) {
        return context(worldPlayer(), handle == null ? null : handle.npc(), handle, new HashMap<>(), random, false);
    }

    ActionContext npcContext(NpcHandle handle, RandomGenerator random) {
        OnlinePlayer world = worldPlayer();
        TbId npc = handle == null ? null : handle.npc();
        VillageLink link = villages.link(null, handle);
        return new PlayerContext(world.id(), "", npc, observed(world, npc, variables(world, npc, new HashMap<>(), link)), world.memory(), world,
                platform.worldView(null, handle), null, random, platform::gameTime, NpcDirector.NONE,
                id -> behaviors.status(handle, null, id), null, null, null, null, id -> isNpcAlive(id == null ? npc : id), null, null,
                builds.view(link));
    }

    String choiceRef(String written) {
        return PositionRefs.choice(content.content(), written);
    }

    private OnlinePlayer worldPlayer() {
        if (worldPlayer == null) {
            worldPlayer = new OnlinePlayer(WORLD_PLAYER, new PlayerState(WORLD_PLAYER, StateLimits.DEFAULT), this::choiceRef);
            worldPlayer.attachQuests(new PlayerQuests(content.quests(), worldPlayer.progress(),
                    () -> context(worldPlayer, null, null, new HashMap<>(), random(), false), null));
        }
        return worldPlayer;
    }

    private ScopedVariables variables(OnlinePlayer player, TbId npc, Map<String, Value> session, VillageLink village) {
        GlobalState global = storage == null ? detachedGlobal : storage.global();
        return (npc == null
                ? ScopedVariables.forPlayer(player.state(), global, session)
                : ScopedVariables.forNpc(player.state(), global, npc, session)).withVillage(village);
    }

    private ActionContext context(OnlinePlayer player, TbId npc, NpcHandle handle, Map<String, Value> session, RandomGenerator random,
            boolean real) {
        UUID id = player.id();
        VillageLink link = villages.link(real ? player : null, handle);
        Relationships shared = real ? relationships.forPlayer(player) : null;
        return new PlayerContext(id, real ? playerName(id) : "", npc, observed(player, npc, variables(player, npc, session, link)), player.memory(), player,
                real ? platform.worldView(id, handle) : null, real ? platform.worldEffects(id, handle) : null, random, platform::gameTime,
                real ? behaviors.director(handle, id) : NpcDirector.NONE, statusId -> behaviors.status(handle, real ? id : null, statusId),
                shared, shared, real ? resumes.access(id) : null, real ? (items, toast) -> itemNotices.received(id, items, toast) : null,
                aliveId -> isNpcAlive(aliveId == null ? npc : aliveId), real ? battles.access(id) : null, real ? builds.control(id, link) : null,
                builds.view(link));
    }

    ActionContext questContext(OnlinePlayer player) {
        return context(player, null, null, new HashMap<>(), random(), true);
    }

    private Variables observed(OnlinePlayer player, TbId npc, ScopedVariables variables) {
        return ObservedVariables.wrap(variables, player.id(), npc, (id, about, ref, old, now) -> variableChanged(id, about, ref, old, now,
                ref.scope() == VariableScope.VILLAGE ? variables.village().orElse(null) : null));
    }

    private void variableChanged(UUID player, TbId npc, VariableRef ref, Value old, Value now, Village village) {
        UUID real = WORLD_PLAYER.equals(player) ? null : player;
        boolean npcScope = ref.scope() == VariableScope.NPC;
        boolean teamScope = ref.scope() == VariableScope.TEAM && real != null;
        if (teamScope) {
            teams.online(real).forEach(teams::refresh);
        } else if (!npcScope) {
            if (real == null || ref.scope() == VariableScope.GLOBAL || ref.scope() == VariableScope.VILLAGE) {
                npcViews.markAllDirty();
            } else {
                npcViews.markDirty(player);
            }
        }
        react("variable change", () -> {
            Collection<UUID> sharing = teamScope ? teams.online(real) : village == null ? List.of() : villages.inside(village);
            criteria.variableChanged(real, npc, ref, now, sharing);
            TalkboxEvents.GLOBAL.variableChanged(real, npcScope ? npc : null, ref.toString(), old, now);
            if (!npcScope) {
                triggers.onVariableChanged(real, ref, old, now, sharing);
            }
        });
    }

    public ServerCommands commands() {
        return commands;
    }

    RespawnService respawns() {
        return respawns;
    }

    void debugging(UUID player, boolean on) {
        if (on) {
            debugging.add(player);
        } else {
            debugging.remove(player);
        }
    }

    Reactions reactions() {
        return reactions;
    }

    void react(String what, Runnable reaction) {
        reactions.post(what, triggers.withCauses(reaction));
    }

    StartQueue startQueue() {
        return startQueue;
    }

    public int moveHomesAboard(Collection<NpcHandle> npcs) {
        return started && npcs != null ? behaviors.service().moveHomesAboard(npcs) : 0;
    }

    BehaviorBridge behaviors() {
        return behaviors;
    }

    QuestWaypointBridge waypoints() {
        return waypoints;
    }

    void clientReady(UUID player) {
        players.clientReady(player);
    }

    void rebuildOnline(UUID player, List<TbId> previousQuests) {
        players.rebuild(player, previousQuests);
    }

    private void logReport(ReloadReport report) {
        if (report.errors() > 0 || report.warnings() > 0) {
            platform.log().warn(report.summary());
        } else {
            platform.log().info(report.summary());
        }
        int logged = 0;
        for (ContentProblems.Problem problem : report.problems()) {
            if (problem.severity() == ContentProblems.Severity.INFO) {
                continue;
            }
            if (logged++ >= MAX_LOGGED_PROBLEMS) {
                platform.log().warn("Talkbox: more problems omitted; run /talkbox lint for the full list");
                break;
            }
            platform.log().warn("Talkbox: " + problem);
        }
    }

    private void ensureConfig() {
        if (config != null) {
            return;
        }
        Path file = platform.configDirectory().resolve(CONFIG_FOLDER).resolve(CONFIG_FILE);
        PackConfigLoader.Result result = PackConfigLoader.load(file);
        for (String warning : result.warnings()) {
            platform.log().warn("Talkbox config: " + warning);
        }
        if (result.created()) {
            platform.log().info("Talkbox created default config " + file);
        }
        config = result.config();
    }

    void requireStarted() {
        if (!started) {
            throw new IllegalStateException("Talkbox server is not started");
        }
    }

    private RandomGenerator random() {
        return new SplittableRandom(options.seeds().getAsLong());
    }

}
