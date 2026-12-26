package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.trigger.server.TriggerMemory;
import com.craisinlord.talkbox.core.trigger.server.TriggerService;
import com.craisinlord.talkbox.core.api.event.SequenceEndKind;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentDiff;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.net.message.SequenceCuesMessage;
import com.craisinlord.talkbox.core.net.message.SequenceEndMessage;
import com.craisinlord.talkbox.core.net.message.SequenceMusicMessage;
import com.craisinlord.talkbox.core.net.message.SequenceStartMessage;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.InputResult;
import com.craisinlord.talkbox.core.runtime.Participant;
import com.craisinlord.talkbox.core.runtime.SessionState;
import com.craisinlord.talkbox.core.runtime.StartResult;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.sequence.SequenceActor;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.SequenceCues;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceMusic;
import com.craisinlord.talkbox.core.sequence.net.SequencePayload;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import com.craisinlord.talkbox.core.sequence.server.SequenceActors;
import com.craisinlord.talkbox.core.sequence.server.SequenceDialogues;
import com.craisinlord.talkbox.core.sequence.server.SequenceObserver;
import com.craisinlord.talkbox.core.sequence.server.SequenceOutcome;
import com.craisinlord.talkbox.core.sequence.server.SequencePlayer;
import com.craisinlord.talkbox.core.sequence.server.SequenceSeenStore;
import com.craisinlord.talkbox.core.sequence.server.SequenceService;
import com.craisinlord.talkbox.core.sequence.server.SequenceStartRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;

final class SequenceBridge implements ServerService {
    static final String SEEN_PREFIX = "sequence:";
    static final String FEATURE = "cutscenes";
    static final int MAX_SETTLED = 16;

    private final TalkboxServer server;
    private final ServerSessions sessions;
    private final SequenceService service;
    private final SequenceActors actors;
    private final Map<UUID, String> origins = new HashMap<>();

    SequenceBridge(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
        this.actors = new SequenceActors(new ActorHost());
        this.service = new SequenceService(server.platform().sequenceStage(), this::send,
                () -> server.config().server().allowSkipCutscenes(), new SeenStore(), server.platform().log());
        this.service.playable(() -> server.config().features().isEnabled(FEATURE));
        this.service.observer(new Listeners());
        this.service.dialogues(new Dialogues());
    }

    @Override
    public String serviceName() {
        return "sequences";
    }

    @Override
    public void playerLeft(UUID player) {
        service.onPlayerLeft(player);
    }

    @Override
    public void contentReloaded(ContentSet content) {
        service.reload(content);
    }

    @Override
    public void stop() {
        service.shutdown();
        actors.releaseAll();
        origins.clear();
    }

    SequenceActors actors() {
        return actors;
    }

    RunningContent.Counts reload(ContentDiff diff) {
        return new RunningContent.Counts(service.finishChanged(diff.in(ContentCategories.SEQUENCE)), 0, 0);
    }

    SequenceService service() {
        return service;
    }

    InputResult start(ConversationSession session, SessionLink link, ConversationEffect.StartSequence effect, SessionEffects effects) {
        UUID player = link.player();
        UUID sessionId = session.id();
        long seq = effect.seq();
        Map<String, NpcHandle> cast = cast(session, link, effect.sequence());
        UUID brought = bring(player, effect.sequence(), cast, session.context());
        SequenceStartRequest request = new SequenceStartRequest(player, effect.sequence(), sessionId,
                cast, session.context(), effects.values(session, link),
                outcome -> {
                    actors.release(brought);
                    resume(player, sessionId, seq, outcome);
                });
        Optional<UUID> run;
        try {
            run = service.start(request);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not start sequence " + effect.sequence() + " for " + player, e);
            run = Optional.empty();
        }
        if (run.isEmpty()) {
            actors.release(brought);
        }
        if (run.isEmpty() && session.state() == SessionState.IN_SEQUENCE) {
            return session.finishSequence(seq);
        }
        return InputResult.ACCEPTED;
    }

    Optional<UUID> standalone(UUID player, TbId sequence) {
        return standalone(player, sequence, null, -1, null);
    }

    boolean launch(UUID player, TbId sequence, String source, TriggerMemory.Unfinished unfinished) {
        Optional<UUID> run = standalone(player, sequence, null, -1, unfinished);
        run.filter(id -> source.startsWith(TriggerService.SOURCE_PREFIX)).filter(id -> service.active(player).filter(active -> active.runId().equals(id)).isPresent())
                .ifPresent(id -> origins.put(id, source));
        return run.isPresent();
    }

    void settle(UUID player) {
        for (int i = 0; i < MAX_SETTLED; i++) {
            SequencePlayer run = service.active(player).orElse(null);
            if (run == null) {
                return;
            }
            String origin = origins.get(run.runId());
            boolean alive = origin == null || server.platform().combatStage().playerAlive(player);
            if (!alive || !run.skipsSafely()) {
                if (origin != null) {
                    server.triggers().service().leaveUnfinished(player, origin,
                            new TriggerMemory.Unfinished(run.timeline().id(), run.timeline().steps().size(), run.ran(),
                                    run.passed()));
                }
                return;
            }
            boolean[] finished = {false};
            server.reactions().looseTurn(() -> finished[0] = service.finishLeaving(player));
            server.reactions().settle();
            if (!finished[0]) {
                return;
            }
        }
    }

    Optional<UUID> standaloneFrom(UUID player, TbId sequence, String track, int step) {
        return standalone(player, sequence, track, step, null);
    }

    private Optional<UUID> standalone(UUID player, TbId sequence, String track, int step, TriggerMemory.Unfinished unfinished) {
        if (server.online(player).isEmpty() || !server.isReady(player)) {
            return Optional.empty();
        }
        Map<String, NpcHandle> cast = new LinkedHashMap<>();
        definition(sequence).ifPresent(definition -> definition.participants().forEach((alias, npc) -> {
            SequenceActor actor = definition.actors().get(alias);
            if (actor == null || actor.kind() == SequenceActor.Kind.NPC) {
                nearbyHandle(player, npc).ifPresent(handle -> cast.put(alias, handle));
            }
        }));
        ActionContext context = server.context(player, null, null, new HashMap<>(), new SplittableRandom(server.options().seeds().getAsLong()));
        UUID brought = bring(player, sequence, cast, context);
        Optional<UUID> run;
        try {
            SequenceStartRequest request = new SequenceStartRequest(player, sequence, null, cast, context, null, outcome -> actors.release(brought))
                    .withValues(ContextValues.of(context, context::playerName, () -> null));
            if (unfinished != null && unfinished.sequence().equals(sequence)) {
                run = service.startAgain(request, unfinished.steps(), unfinished.ran(), unfinished.passed());
            } else {
                run = track == null ? service.start(request) : service.startFrom(request, track, step);
            }
        } catch (RuntimeException e) {
            actors.release(brought);
            throw e;
        }
        if (run.isEmpty()) {
            actors.release(brought);
        }
        return run;
    }

    private UUID bring(UUID player, TbId sequence, Map<String, NpcHandle> cast, ActionContext context) {
        Optional<SequenceDefinition> definition = definition(sequence);
        if (definition.isEmpty() || definition.get().actors().isEmpty()) {
            return null;
        }
        try {
            return actors.bring(player, definition.get(), cast, context, server.platform().sequenceStage());
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not bring the actors of " + sequence + " for " + player, e);
            return null;
        }
    }

    List<String> command(UUID player, TbId sequence, boolean started) {
        if (sequence == null || !service.exists(sequence)) {
            return List.of("Unknown sequence " + sequence);
        }
        String name = player == null ? "nobody" : server.playerName(player);
        return List.of(started ? "Started sequence " + sequence + " for " + name : name + ": not ready for Talkbox sequences");
    }

    private void resume(UUID player, UUID sessionId, long seq, SequenceOutcome outcome) {
        if (!SequenceService.resumesConversation(outcome)) {
            return;
        }
        sessions.active(player, sessionId).ifPresent(session -> {
            InputResult result = outcome.reason() == SequenceEnd.Reason.SKIPPED ? session.skipSequence(seq) : session.finishSequence(seq);
            if (!result.accepted()) {
                server.platform().log().warn("Talkbox could not resume " + sessionId + " after sequence " + outcome.sequence() + ": "
                        + result.detail());
            }
        });
    }

    private Map<String, NpcHandle> cast(ConversationSession session, SessionLink link, TbId sequence) {
        Map<String, NpcHandle> cast = new LinkedHashMap<>();
        Optional<SequenceDefinition> definition = definition(sequence);
        if (definition.isEmpty()) {
            return cast;
        }
        for (Map.Entry<String, TbId> entry : definition.get().participants().entrySet()) {
            TbId npc = entry.getValue();
            SequenceActor actor = definition.get().actors().get(entry.getKey());
            if (actor != null && actor.kind() == SequenceActor.Kind.TEMPLATE) {
                continue;
            }
            if (link.handle() != null && link.handle().npc().equals(npc)) {
                cast.put(entry.getKey(), link.handle());
                continue;
            }
            Optional<SessionLink.Member> member = link.member(npc);
            if (member.isPresent()) {
                server.platform().resolveNpc(member.get().handle().handle()).ifPresent(handle -> cast.put(entry.getKey(), handle));
            }
            for (Participant participant : session.participants().all()) {
                if (npc.equals(participant.npc()) && participant.handle() != null) {
                    server.platform().resolveNpc(participant.handle()).ifPresent(handle -> cast.put(entry.getKey(), handle));
                    break;
                }
            }
            if (!cast.containsKey(entry.getKey())) {
                nearbyHandle(link.player(), npc).ifPresent(handle -> cast.put(entry.getKey(), handle));
            }
        }
        return cast;
    }

    private Optional<NpcHandle> nearbyHandle(UUID player, TbId npc) {
        return server.online(player).flatMap(online -> online.nearby().values().stream()
                .filter(handle -> handle.npc().equals(npc) && server.npcViews().canSee(player, handle))
                .findFirst());
    }

    private Optional<SequenceDefinition> definition(TbId sequence) {
        return service.timeline(sequence).map(timeline -> timeline.definition());
    }

    private void send(UUID player, SequencePayload payload) {
        if (payload instanceof SequenceStart start) {
            server.outbound().send(player, new SequenceStartMessage(start));
        } else if (payload instanceof SequenceCues cues) {
            server.outbound().send(player, new SequenceCuesMessage(cues));
        } else if (payload instanceof SequenceEnd end) {
            server.outbound().send(player, new SequenceEndMessage(end));
        } else if (payload instanceof SequenceMusic music) {
            server.outbound().send(player, new SequenceMusicMessage(music));
        } else {
            server.platform().log().warn("Talkbox cannot send sequence payload " + payload.getClass().getSimpleName());
        }
    }

    private static SequenceEndKind kind(SequenceEnd.Reason reason) {
        return switch (reason) {
            case FINISHED -> SequenceEndKind.FINISHED;
            case SKIPPED -> SequenceEndKind.SKIPPED;
            case CANCELLED -> SequenceEndKind.CANCELLED;
            case ERROR -> SequenceEndKind.ERROR;
        };
    }

    private final class Listeners implements SequenceObserver {
        @Override
        public void started(SequencePlayer run) {
            server.react("sequence start listener",
                    () -> TalkboxEvents.GLOBAL.sequenceStarted(run.player(), run.runId(), run.timeline().id()));
        }

        @Override
        public void ended(SequenceOutcome outcome) {
            origins.remove(outcome.runId());
            server.react("sequence end listener", () -> TalkboxEvents.GLOBAL.sequenceEnded(outcome.player(), outcome.runId(),
                    outcome.sequence(), kind(outcome.reason())));
        }
    }

    private final class Dialogues implements SequenceDialogues {
        @Override
        public Optional<UUID> open(UUID player, UUID outerSession, TbId dialogue, String node, NpcHandle speaker, Map<String, NpcHandle> cast) {
            if (outerSession != null) {
                server.platform().log().warn("Talkbox: a dialogue step cannot open " + dialogue
                        + " in a sequence played from a conversation; that conversation is still waiting");
                return Optional.empty();
            }
            if (server.content().content().dialogue(dialogue).isEmpty()) {
                server.platform().log().warn("Talkbox: unknown dialogue " + dialogue + " in a sequence dialogue step");
                return Optional.empty();
            }
            NpcHandle main = speaker == null ? null : server.platform().resolveNpc(speaker.handle()).orElse(null);
            NpcDefinition npc = main == null ? null : server.content().content().npc(main.npc()).orElse(null);
            List<SessionLink.Member> members = new ArrayList<>();
            for (NpcHandle each : cast.values()) {
                Optional<NpcHandle> current = server.platform().resolveNpc(each.handle());
                Optional<NpcDefinition> definition = current.flatMap(handle -> server.content().content().npc(handle.npc()));
                if (current.isPresent() && definition.isPresent()) {
                    members.add(new SessionLink.Member(definition.get(), current.get()));
                }
            }
            StartResult result = sessions.startOverSequence(player, npc == null ? null : main, npc, members, dialogue, node);
            if (!(result instanceof StartResult.Started started)) {
                server.platform().log().warn("Talkbox: sequence dialogue " + dialogue + " did not start: " + result);
                return Optional.empty();
            }
            UUID id = started.session().id();
            return sessions.active(player, id).map(session -> id);
        }

        @Override
        public void close(UUID player, UUID session) {
            sessions.endIfCurrent(player, session, "The sequence ended");
        }
    }

    private static final double WAYSTONE_SEARCH = 32.0;

    private final class ActorHost implements SequenceActors.Host {
        @Override
        public boolean enabled() {
            return server.config().features().isEnabled(FEATURE);
        }

        @Override
        public Optional<TbId> dimension(UUID player) {
            return server.platform().motionStage().playerDimension(player);
        }

        @Override
        public Optional<String> spawn(TbId npc, TbId dimension, Vec3 pos, float yaw, boolean seat) {
            if (server.content().content().npc(npc).isEmpty()) {
                return Optional.empty();
            }
            return server.platform().combatStage().spawnActor(npc, dimension, pos, yaw, seat);
        }

        @Override
        public Optional<NpcHandle> handle(String entity, TbId npc) {
            return server.platform().resolveNpc(entity);
        }

        @Override
        public void effect(TbId dimension, Vec3 pos, String effect) {
            server.platform().combatStage().arrivalEffect(dimension, pos, effect);
        }

        @Override
        public void remove(String entity, String effect) {
            server.platform().combatStage().remove(entity, effect);
        }

        @Override
        public Optional<Vec3> waystoneNear(TbId dimension, Vec3 pos) {
            return server.platform().combatStage().waystoneNear(dimension, pos, WAYSTONE_SEARCH);
        }

        @Override
        public boolean busyElsewhere(TbId npc) {
            return server.battles().service().isAway(npc);
        }

        @Override
        public void warn(String message) {
            server.platform().log().warn("Talkbox: " + message);
        }
    }

    private final class SeenStore implements SequenceSeenStore {
        @Override
        public boolean hasSeen(UUID player, TbId sequence) {
            return server.online(player).map(online -> online.state().lastSeen(SEEN_PREFIX + sequence).isPresent()).orElse(false);
        }

        @Override
        public void markSeen(UUID player, TbId sequence) {
            server.online(player).ifPresent(online -> online.state().recordSeen(SEEN_PREFIX + sequence, server.platform().gameTime()));
        }
    }
}
