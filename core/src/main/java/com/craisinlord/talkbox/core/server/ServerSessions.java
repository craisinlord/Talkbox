package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.server.MotionStage;
import com.craisinlord.talkbox.core.content.ContentLookup;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.debug.TraceEvent;
import com.craisinlord.talkbox.core.debug.TraceFormatter;
import com.craisinlord.talkbox.core.debug.TraceRecorder;
import com.craisinlord.talkbox.core.debug.TraceSink;
import com.craisinlord.talkbox.core.facing.Facing;
import com.craisinlord.talkbox.core.facing.FacingBody;
import com.craisinlord.talkbox.core.facing.FacingMath;
import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentDiff;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.RunningActions;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.CloseConversation;
import com.craisinlord.talkbox.core.net.message.CloseReason;
import com.craisinlord.talkbox.core.net.message.ConversationPause;
import com.craisinlord.talkbox.core.net.message.NpcFacingMessage;
import com.craisinlord.talkbox.core.net.message.DebugTrace;
import com.craisinlord.talkbox.core.net.message.OpenConversation;
import com.craisinlord.talkbox.core.npc.NpcLook;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.runtime.ContextRequest;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.Participant;
import com.craisinlord.talkbox.core.runtime.ReloadOutcome;
import com.craisinlord.talkbox.core.runtime.RuntimeLimits;
import com.craisinlord.talkbox.core.runtime.SessionEnvironment;
import com.craisinlord.talkbox.core.runtime.SessionListener;
import com.craisinlord.talkbox.core.runtime.SessionManager;
import com.craisinlord.talkbox.core.runtime.StartRequest;
import com.craisinlord.talkbox.core.runtime.StartResult;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import com.craisinlord.talkbox.core.runtime.resume.ResumeStore;
import com.craisinlord.talkbox.core.state.MemoryWriter;
import com.craisinlord.talkbox.core.world.ItemGroup;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Predicate;

final class ServerSessions implements SessionEnvironment, SessionListener, TraceSink, ServerService {
    static final TbId PLAYER_SPEAKER = TbId.talkbox("player");
    static final TbId DEFAULT_CAMERA = TbId.talkbox("default");
    static final TbId NO_CAMERA = TbId.talkbox("none");
    static final double RANGE_TOLERANCE = 2.0;
    static final float FACING_TOLERANCE = 2f;
    private static final int MAX_PENDING_DEBUG = 64;

    private final TalkboxServer server;
    private final SessionManager manager;
    private final SessionEffects effects;
    private final SessionCast cast;
    private final TraceRecorder recorder = new TraceRecorder();
    private final Map<UUID, SessionLink> links = new HashMap<>();
    private final Map<UUID, UUID> owners = new HashMap<>();
    private final Map<UUID, List<String>> pendingDebug = new HashMap<>();
    private final Map<UUID, ConversationInfo> infos = new HashMap<>();
    private final Set<UUID> replacing = new HashSet<>();
    private Pending pending;

    private record Pending(UUID player, NpcHandle handle, NpcDefinition npc, int priority, List<SessionLink.Member> cast, boolean overSequence) {}

    ServerSessions(TalkboxServer server) {
        this.server = server;
        this.manager = new SessionManager(this, this, this);
        this.effects = new SessionEffects(server, this);
        this.cast = new SessionCast(server, this);
    }

    @Override
    public String serviceName() {
        return "conversations";
    }

    @Override
    public void playerLeft(UUID player) {
        end(player, CloseReason.PLAYER_CLOSED, "Player left");
    }

    SessionManager manager() {
        return manager;
    }

    TraceRecorder recorder() {
        return recorder;
    }

    SessionEffects effects() {
        return effects;
    }

    Optional<SessionLink> link(UUID sessionId) {
        return Optional.ofNullable(links.get(sessionId));
    }

    Optional<ConversationSession> active(UUID player, UUID sessionId) {
        return manager.session(player).filter(session -> session.id().equals(sessionId) && session.isActive());
    }

    boolean hasSession(UUID player) {
        return manager.session(player).isPresent();
    }

    StartResult start(UUID player, NpcHandle handle, NpcDefinition npc, TbId dialogue, String node, TriggerKind trigger) {
        return start(new StartSpec(player, handle, npc, List.of(), dialogue, node, trigger, StartSpec.defaultPriority(trigger)));
    }

    StartResult startOverSequence(UUID player, NpcHandle handle, NpcDefinition npc, List<SessionLink.Member> cast, TbId dialogue, String node) {
        return start(new StartSpec(player, handle, npc, List.of(), dialogue, node, TriggerKind.API, SessionLink.PRIORITY_COMMAND, cast, true));
    }

    boolean endIfCurrent(UUID player, UUID sessionId, String detail) {
        Optional<ConversationSession> session = manager.session(player);
        return session.isPresent() && session.get().id().equals(sessionId) && end(player, CloseReason.FINISHED, detail);
    }

    private void whileReplacing(boolean replaced, UUID player, Runnable body) {
        if (!replaced || !replacing.add(player)) {
            body.run();
            return;
        }
        try {
            body.run();
        } finally {
            replacing.remove(player);
        }
    }

    StartResult start(StartSpec spec) {
        UUID player = spec.player();
        if (replacing.contains(player)) {
            return new StartResult.Failed(StartResult.Failure.NO_ENTRY, "Another conversation is being started");
        }
        NpcHandle handle = spec.handle();
        NpcDefinition npc = spec.npc();
        List<Participant> participants = new ArrayList<>();
        if (npc != null) {
            String handleText = handle == null ? null : handle.handle();
            Participant.Kind kind = handle != null && handle.kind() == NpcHandle.Kind.BLOCK ? Participant.Kind.BLOCK : Participant.Kind.NPC;
            participants.add(new Participant(kind, speakerOf(npc), npc.id(), handleText));
        }
        participants.addAll(spec.extraParticipants());
        participants.add(Participant.player(PLAYER_SPEAKER, player.toString()));
        Pending outer = pending;
        pending = new Pending(player, handle, npc, spec.priority(), spec.cast(), spec.overSequence());
        try {
            return manager.start(new StartRequest(player, spec.dialogue(), spec.node(), participants, spec.trigger()));
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not start " + spec.dialogue() + " for " + player, e);
            return new StartResult.Failed(StartResult.Failure.NO_ENTRY, "Start failed: " + e.getMessage());
        } finally {
            pending = outer;
        }
    }

    boolean takesPart(UUID player, NpcHandle handle) {
        Optional<ConversationSession> session = manager.session(player);
        if (session.isEmpty()) {
            return false;
        }
        SessionLink link = links.get(session.get().id());
        if (link != null && link.involves(handle)) {
            return true;
        }
        return session.get().participants().all().stream().anyMatch(participant -> handle.handle().equals(participant.handle()));
    }

    boolean isTalking(NpcHandle handle) {
        return links.values().stream().anyMatch(link -> link.involves(handle));
    }

    int currentPriority(UUID player) {
        return manager.session(player).map(session -> links.get(session.id())).map(SessionLink::priority).orElse(Integer.MIN_VALUE);
    }

    boolean end(UUID player, CloseReason reason, String detail) {
        Optional<ConversationSession> session = manager.session(player);
        if (session.isEmpty()) {
            return false;
        }
        SessionLink link = links.get(session.get().id());
        if (link != null) {
            link.overrideClose(reason);
        }
        return manager.end(player, EndReason.STOPPED, detail);
    }

    void endAll(CloseReason reason, String detail) {
        for (SessionLink link : new ArrayList<>(links.values())) {
            link.overrideClose(reason);
        }
        manager.endAll(EndReason.STOPPED, detail);
    }

    RunningContent.Counts reload(ContentDiff diff) {
        int kept = 0;
        int refreshed = 0;
        int ended = 0;
        for (ConversationSession session : manager.sessions()) {
            switch (reload(session, diff)) {
                case KEPT -> kept++;
                case REFRESHED -> refreshed++;
                case ENDED -> ended++;
            }
        }
        return new RunningContent.Counts(kept, refreshed, ended);
    }

    private ReloadOutcome reload(ConversationSession session, ContentDiff diff) {
        SessionLink link = links.get(session.id());
        Predicate<TbId> npcs = diff.in(ContentCategories.NPC);
        boolean npcChanged = link != null && link.actors().stream().anyMatch(member -> npcs.test(member.npc().id()))
                || session.participants().all().stream().anyMatch(participant -> npcs.test(participant.npc()));
        if (link != null && link.npc() != null && npcs.test(link.npc().id())) {
            Optional<NpcDefinition> npc = content().npc(link.npc().id());
            if (npc.isEmpty()) {
                end(link.player(), CloseReason.FINISHED, "Talkbox content reloaded and NPC " + link.npc().id() + " no longer exists");
                return ReloadOutcome.ENDED;
            }
            link.npc(npc.get());
        }
        ReloadOutcome outcome = session.reload(diff.in(ContentCategories.DIALOGUE), this::current);
        if (npcChanged && link != null && session.isActive()) {
            cast.reloaded(session, link, npcs);
        }
        return npcChanged && outcome == ReloadOutcome.KEPT ? ReloadOutcome.REFRESHED : outcome;
    }

    private Participant current(Participant participant) {
        if (participant.npc() == null || participant.kind() == Participant.Kind.ITEM || participant.kind() == Participant.Kind.PLAYER) {
            return participant;
        }
        return content().npc(participant.npc())
                .map(npc -> new Participant(participant.kind(), speakerOf(npc), participant.npc(), participant.handle()))
                .orElse(participant);
    }

    void facePlayers() {
        for (ConversationSession session : manager.sessions()) {
            SessionLink link = links.get(session.id());
            if (link == null) {
                continue;
            }
            if (session.waitsOnWorld()) {
                link.forgetFacings();
                continue;
            }
            NpcHandle speaker = cast.speakerHandle(link).orElse(null);
            for (SessionLink.Member actor : link.actors()) {
                face(link, actor, speaker);
            }
        }
    }

    private void face(SessionLink link, SessionLink.Member actor, NpcHandle speaker) {
        NpcHandle handle = actor.handle();
        if (handle.kind() != NpcHandle.Kind.ENTITY || !actor.npc().behavior().lookAtPlayer()) {
            return;
        }
        MotionStage stage = server.platform().motionStage();
        String pose = server.npcViews().look(link.player(), handle).map(NpcLook::pose).orElse(null);
        Optional<FacingBody> body = stage.facingBody(handle, link.player(), pose);
        if (speaker != null && !speaker.handle().equals(handle.handle())) {
            Optional<FacingBody> other = stage.facingBody(speaker, link.player(), null);
            body = body.map(own -> other.map(seen -> own.lookingAt(seen.eyes())).orElse(own));
        }
        Facing facing = body.flatMap(FacingMath::towards).orElse(null);
        if (facing != null && !facing.closeTo(link.faced(handle), FACING_TOLERANCE)) {
            link.faced(handle, facing);
            stage.faceNpc(handle, facing);
            server.outbound().send(link.player(), new NpcFacingMessage(handle, facing));
        }
    }

    void animate(SessionLink link, ConversationEffect.Animate animate) {
        NpcHandle actor = cast.actor(link, animate.speaker()).orElse(null);
        if (actor == null) {
            return;
        }
        if (animate.kind() == ConversationEffect.Animate.Kind.GESTURE) {
            server.platform().motionStage().gesture(actor, animate.name(), animate.ticks());
        } else {
            server.showEmote(actor, animate.name(), animate.ticks());
        }
    }

    void worldRan() {
        links.values().forEach(SessionLink::forgetFacings);
    }

    void checkRanges(Predicate<UUID> due) {
        if (manager.activeCount() == 0) {
            return;
        }
        for (ConversationSession session : manager.sessions()) {
            SessionLink link = links.get(session.id());
            if (link == null || !due.test(link.player()) || link.handle() == null || link.handle().kind() == NpcHandle.Kind.VIRTUAL
                    || link.handle().kind() == NpcHandle.Kind.ITEM) {
                continue;
            }
            if (server.platform().resolveNpc(link.handle().handle()).isEmpty()) {
                end(link.player(), CloseReason.SPEAKER_UNAVAILABLE, "Speaker is no longer available");
            } else if (!inRange(link)) {
                end(link.player(), CloseReason.OUT_OF_RANGE, "Player walked out of range");
            }
        }
    }

    void damaged(UUID player) {
        Optional<ConversationSession> session = manager.session(player);
        SessionLink link = session.map(s -> links.get(s.id())).orElse(null);
        if (link != null && !RunningActions.isRunningFor(player) && endsOnDamage(session.get())) {
            link.markDamaged();
        }
    }

    private boolean endsOnDamage(ConversationSession session) {
        boolean otherwise = server.config().server().endOnDamage();
        return content().dialogue(session.dialogue()).map(dialogue -> dialogue.endsOnDamage(otherwise)).orElse(otherwise);
    }

    void endDamaged() {
        for (SessionLink link : new ArrayList<>(links.values())) {
            if (link.damaged()) {
                end(link.player(), CloseReason.HURT, "Player took damage");
            }
        }
    }

    boolean inRange(SessionLink link) {
        if (link.handle() == null || link.handle().kind() == NpcHandle.Kind.VIRTUAL || link.handle().kind() == NpcHandle.Kind.ITEM
                || link.npc() == null || server.behaviors().walkingFor(link.player(), link.handle())) {
            return true;
        }
        double distance = server.platform().distanceTo(link.player(), link.handle());
        return distance <= Math.max(link.npc().behavior().interactionRange(), link.startDistance()) + RANGE_TOLERANCE;
    }

    static TbId speakerOf(NpcDefinition npc) {
        return npc.speaker() != null ? npc.speaker() : npc.id();
    }

    @Override
    public void turn(Runnable body) {
        server.reactions().turn(body);
    }

    @Override
    public void settle() {
        server.reactions().settle();
    }

    @Override
    public ContentLookup content() {
        return server.content().content();
    }

    @Override
    public ActionContext context(ContextRequest request) {
        NpcHandle handle = pending != null && pending.player().equals(request.player()) ? pending.handle() : null;
        return server.context(request.player(), request.npc(), handle, new HashMap<>(), new SplittableRandom(server.options().seeds().getAsLong()));
    }

    @Override
    public MemoryWriter memory(UUID player) {
        return server.requireOnline(player).memory();
    }

    @Override
    public ResumeStore resumes(UUID player) {
        return server.resumes().store(player);
    }

    @Override
    public long gameTime() {
        return server.platform().gameTime();
    }

    @Override
    public long nextSeed() {
        return server.options().seeds().getAsLong();
    }

    @Override
    public RuntimeLimits limits() {
        int steps = Math.max(1, server.config().limits().maxStepsPerTick());
        return new RuntimeLimits(steps, RuntimeLimits.DEFAULT.maxNodesWithoutInteraction(), RuntimeLimits.DEFAULT.maxCallDepth());
    }

    @Override
    public void onStarted(ConversationSession session) {
        NpcHandle handle = pending == null ? null : pending.handle();
        NpcDefinition npc = pending == null ? null : pending.npc();
        int priority = pending == null ? SessionLink.PRIORITY_INTERACT : pending.priority();
        SessionLink link = new SessionLink(session.id(), session.playerId(), handle, npc, priority);
        links.put(session.id(), link);
        UUID player = session.playerId();
        if (handle != null) {
            link.startDistance(server.platform().distanceTo(player, handle));
        }
        boolean overSequence = pending != null && pending.overSequence();
        if (pending != null) {
            for (SessionLink.Member member : pending.cast()) {
                if (handle != null && handle.handle().equals(member.handle().handle()) || link.hasNpc(member.npc().id())) {
                    continue;
                }
                link.join(member);
                server.platform().setNpcTalking(member.handle(), player, true);
                server.behaviors().talking(member.handle(), member.npc(), true);
            }
        }
        OpenConversation open = open(session, handle, overSequence);
        link.pauses(open.pauseSingleplayer());
        server.outbound().send(player, open);
        server.npcViews().markDirty(player);
        if (handle != null) {
            server.platform().setNpcTalking(handle, player, true);
            server.barks().conversationStarted(player, handle);
            server.behaviors().talking(handle, npc, true);
        }
        cast.started(session, link);
        List<String> buffered = pendingDebug.remove(session.id());
        if (buffered != null) {
            for (String line : buffered) {
                sendDebug(player, session.id(), line);
            }
        }
        if (npc != null) {
            server.postQuestEvent(player, new QuestEvent.Talk(npc.id()));
            server.relationships().talked(player, npc.id());
            server.criteria().talkedTo(player, npc.id(), session.dialogue());
        }
        ConversationInfo started = info(session.id(), player, session.dialogue());
        server.react("conversation start listener", () -> TalkboxEvents.GLOBAL.conversationStarted(started));
    }

    private ConversationInfo info(UUID session, UUID player, TbId dialogue) {
        return infos.computeIfAbsent(session, key -> {
            NpcDefinition npc = links.containsKey(key) ? links.get(key).npc()
                    : pending != null && pending.player().equals(player) ? pending.npc() : null;
            return new ConversationInfo(player, key, npc == null ? null : npc.id(), dialogue);
        });
    }

    @Override
    public void onEffect(ConversationSession session, ConversationEffect effect) {
        SessionLink link = links.get(session.id());
        if (link == null) {
            return;
        }
        if (effect instanceof ConversationEffect.End end) {
            links.remove(session.id());
            owners.remove(session.id());
            pendingDebug.remove(session.id());
            CloseReason reason = link.closeOverride() != null ? link.closeOverride() : closeReason(end.reason());
            server.sequences().service().cancelSession(session.id(), "Conversation ended");
            server.sequences().service().dialogueEnded(link.player(), session.id());
            server.trades().sessionEnded(link.player(), session.id());
            server.outbound().send(link.player(), new CloseConversation(session.id(), reason));
            if (link.handle() != null) {
                server.platform().setNpcTalking(link.handle(), link.player(), false);
                if (!isTalking(link.handle())) {
                    server.behaviors().talking(link.handle(), link.npc(), false);
                }
            }
            cast.release(link);
            server.startQueue().sessionEnded(link.player());
            server.online(link.player()).ifPresent(OnlinePlayer::markMarkersDirty);
            server.npcViews().markDirty(link.player());
            ConversationInfo known = infos.remove(session.id());
            ConversationInfo info = known != null ? known
                    : new ConversationInfo(link.player(), session.id(), link.npc() == null ? null : link.npc().id(), session.dialogue());
            boolean replaced = end.reason() == EndReason.REPLACED;
            whileReplacing(replaced, link.player(), () -> server.barks().conversationEnded(link.player(), link.handle(), session.dialogue(), end.reason()));
            server.react("conversation end", () -> whileReplacing(replaced, link.player(),
                    () -> TalkboxEvents.GLOBAL.conversationEnded(info, end.reason().name().toLowerCase(Locale.ROOT))));
            if (end.reason().isError()) {
                server.platform().log().warn("Talkbox conversation " + session.id() + " ended with " + end.reason() + ": " + end.detail());
            }
            return;
        }
        if (link.changesPause(!session.waitsOnWorld())) {
            server.outbound().send(link.player(), new ConversationPause(session.id(), !session.waitsOnWorld()));
        }
        server.npcViews().markDirty(link.player());
        cast.before(session, link, effect);
        effects.apply(session, link, effect);
    }

    @Override
    public void record(TraceEvent event) {
        recorder.record(event);
        if (event instanceof TraceEvent.SessionStarted started) {
            owners.put(started.session(), started.player());
        }
        UUID player = owners.get(event.session());
        if (player == null) {
            return;
        }
        if (event instanceof TraceEvent.SessionStarted started) {
            info(started.session(), player, started.dialogue());
        }
        if (event instanceof TraceEvent.NodeEntered entered) {
            server.postQuestEvent(player, new QuestEvent.NodeReached(entered.dialogue(), entered.node()));
            ConversationInfo info = info(event.session(), player, entered.dialogue()).withDialogue(entered.dialogue());
            server.criteria().nodeReached(player, entered.dialogue(), entered.node(), info.npc());
            server.react("node listener", () -> TalkboxEvents.GLOBAL.nodeReached(info, entered.node()));
        } else if (event instanceof TraceEvent.ItemsHandedIn handedIn) {
            TbId npc = info(event.session(), player, null).npc();
            for (ItemGroup group : handedIn.items()) {
                server.postQuestEvent(player, new QuestEvent.HandIn(null, npc, group.item(), group.tags(), group.count()));
            }
        } else if (event instanceof TraceEvent.LineShown shown) {
            ConversationInfo info = info(event.session(), player, null);
            server.react("line listener", () -> TalkboxEvents.GLOBAL.lineShown(info, shown.ref(), shown.speaker()));
        } else if (event instanceof TraceEvent.ChoiceChosen chosen) {
            ConversationInfo info = info(event.session(), player, null);
            server.react("choice listener", () -> TalkboxEvents.GLOBAL.choiceMade(info, chosen.ref()));
        }
        if (server.isDebugging(player)) {
            String text = String.join("\n", TraceFormatter.formatAll(List.of(event)));
            if (links.containsKey(event.session())) {
                sendDebug(player, event.session(), text);
            } else {
                List<String> buffer = pendingDebug.computeIfAbsent(event.session(), key -> new ArrayList<>());
                if (buffer.size() < MAX_PENDING_DEBUG) {
                    buffer.add(text);
                }
            }
        }
        if (event instanceof TraceEvent.SessionEnded && !links.containsKey(event.session())) {
            owners.remove(event.session());
            pendingDebug.remove(event.session());
            infos.remove(event.session());
        }
    }

    private void sendDebug(UUID player, UUID session, String text) {
        server.outbound().send(player, new DebugTrace(session, Texts.clip(text, NetLimits.MAX_DEBUG_TRACE_CHARS)));
    }

    private OpenConversation open(ConversationSession session, NpcHandle handle, boolean overSequence) {
        Set<TbId> speakers = new LinkedHashSet<>();
        for (Participant participant : session.participants().all()) {
            if (participant.kind() != Participant.Kind.PLAYER) {
                speakers.add(participant.speaker());
            }
        }
        Optional<DialogueDefinition> dialogue = session.dialogue() == null ? Optional.empty() : content().dialogue(session.dialogue());
        dialogue.map(DialogueDefinition::defaultSpeaker).ifPresent(speakers::add);
        List<TbId> speakerIds = new ArrayList<>(speakers);
        if (speakerIds.size() > NetLimits.MAX_SPEAKERS) {
            speakerIds = speakerIds.subList(0, NetLimits.MAX_SPEAKERS);
        }
        TbId theme = dialogue.map(DialogueDefinition::theme).orElse(null);
        Integer entity = handle != null && handle.kind() == NpcHandle.Kind.ENTITY && handle.networkId() >= 0 ? handle.networkId() : null;
        boolean pause = !overSequence && server.config().server().pauseSingleplayer() && server.platform().isSingleplayerHost(session.playerId());
        TbId camera = dialogue.map(DialogueDefinition::camera).orElse(overSequence ? NO_CAMERA : DEFAULT_CAMERA);
        return new OpenConversation(session.id(), entity, speakerIds, theme, camera, null, pause);
    }

    private static CloseReason closeReason(EndReason reason) {
        switch (reason) {
            case CLOSED_BY_PLAYER:
                return CloseReason.PLAYER_CLOSED;
            case REPLACED:
                return CloseReason.REPLACED;
            case ERROR:
            case LOOP_GUARD:
                return CloseReason.ERROR;
            default:
                return CloseReason.FINISHED;
        }
    }
}
