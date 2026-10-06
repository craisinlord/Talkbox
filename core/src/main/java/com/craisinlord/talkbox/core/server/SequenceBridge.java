package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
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
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.InputResult;
import com.craisinlord.talkbox.core.runtime.Participant;
import com.craisinlord.talkbox.core.runtime.SessionState;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition;
import com.craisinlord.talkbox.core.sequence.net.SequenceCues;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceMusic;
import com.craisinlord.talkbox.core.sequence.net.SequencePayload;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import com.craisinlord.talkbox.core.sequence.server.SequenceObserver;
import com.craisinlord.talkbox.core.sequence.server.SequenceOutcome;
import com.craisinlord.talkbox.core.sequence.server.SequencePlayer;
import com.craisinlord.talkbox.core.sequence.server.SequenceSeenStore;
import com.craisinlord.talkbox.core.sequence.server.SequenceService;
import com.craisinlord.talkbox.core.sequence.server.SequenceStartRequest;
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

    private final TalkboxServer server;
    private final ServerSessions sessions;
    private final SequenceService service;

    SequenceBridge(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
        this.service = new SequenceService(server.platform().sequenceStage(), this::send,
                () -> server.config().server().allowSkipCutscenes(), new SeenStore(), server.platform().log());
        this.service.playable(() -> server.config().features().isEnabled(FEATURE));
        this.service.observer(new Listeners());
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
        SequenceStartRequest request = new SequenceStartRequest(player, effect.sequence(), sessionId,
                cast(session, link, effect.sequence()), session.context(), effects.values(session, link),
                outcome -> resume(player, sessionId, seq, outcome));
        Optional<UUID> run;
        try {
            run = service.start(request);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not start sequence " + effect.sequence() + " for " + player, e);
            run = Optional.empty();
        }
        if (run.isEmpty() && session.state() == SessionState.IN_SEQUENCE) {
            return session.finishSequence(seq);
        }
        return InputResult.ACCEPTED;
    }

    Optional<UUID> standalone(UUID player, TbId sequence) {
        if (server.online(player).isEmpty() || !server.isReady(player)) {
            return Optional.empty();
        }
        Map<String, NpcHandle> cast = new LinkedHashMap<>();
        definition(sequence).ifPresent(definition -> definition.participants().forEach((alias, npc) -> nearbyHandle(player, npc)
                .ifPresent(handle -> cast.put(alias, handle))));
        ActionContext context = server.context(player, null, null, new HashMap<>(), new SplittableRandom(server.options().seeds().getAsLong()));
        return service.start(SequenceStartRequest.standalone(player, sequence, cast, context)
                .withValues(ContextValues.of(context, context::playerName, () -> null)));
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
            server.react("sequence end listener", () -> TalkboxEvents.GLOBAL.sequenceEnded(outcome.player(), outcome.runId(),
                    outcome.sequence(), kind(outcome.reason())));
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
