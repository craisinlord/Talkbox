package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.debug.TraceSink;
import com.craisinlord.talkbox.core.runtime.StartResult.Failure;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;
import com.craisinlord.talkbox.core.runtime.resume.ResumeRules;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class SessionManager {
    private final SessionEnvironment env;
    private final SessionListener listener;
    private final TraceSink trace;
    private final SessionListener relay = new Relay();
    private final Map<UUID, ConversationSession> active = new LinkedHashMap<>();

    public SessionManager(SessionEnvironment env, SessionListener listener, TraceSink trace) {
        this.env = Objects.requireNonNull(env, "env");
        this.listener = listener == null ? SessionListener.NONE : listener;
        this.trace = trace == null ? TraceSink.NONE : trace;
    }

    public SessionManager(SessionEnvironment env, SessionListener listener) {
        this(env, listener, TraceSink.NONE);
    }

    public StartResult start(StartRequest request) {
        Objects.requireNonNull(request, "request");
        Participants participants = Participants.of(request.participants());
        TbId dialogueId = request.dialogue();
        if (dialogueId == null) {
            Optional<TbId> npcId = participants.primaryNpcId();
            if (npcId.isEmpty()) {
                return new StartResult.Failed(Failure.NO_DIALOGUE, "No dialogue given and no NPC participant");
            }
            Optional<NpcDefinition> npc = env.content().npc(npcId.get());
            if (npc.isEmpty()) {
                return new StartResult.Failed(Failure.UNKNOWN_NPC, "Unknown NPC " + npcId.get());
            }
            dialogueId = npc.get().dialogue();
            if (dialogueId == null) {
                return new StartResult.Failed(Failure.NO_DIALOGUE, "NPC " + npcId.get() + " has no dialogue");
            }
        }
        Optional<DialogueDefinition> definition = env.content().dialogue(dialogueId);
        if (definition.isEmpty()) {
            return new StartResult.Failed(Failure.UNKNOWN_DIALOGUE, "Unknown dialogue " + dialogueId);
        }
        if (request.node() != null && definition.get().node(request.node()).isEmpty()) {
            return new StartResult.Failed(Failure.UNKNOWN_NODE, "Unknown node '" + request.node() + "' in " + dialogueId);
        }
        ConversationSession session = new ConversationSession(
                UUID.randomUUID(), request.player(), participants, request.trigger(), env.nextSeed(), env, relay, trace);
        session.announce(definition.get());
        ConversationSession previous = active.get(request.player());
        Optional<ResumePoint> resume = Optional.empty();
        if (request.node() == null && ResumeRules.resumesOn(request.trigger())) {
            if (previous != null) {
                previous.saveResume(EndReason.REPLACED);
            }
            resume = session.findResume(definition.get());
        }
        Target target = resume.isPresent() ? null : session.prepare(definition.get(), request.node());
        if (target == null && resume.isEmpty()) {
            String detail = "No entry of " + dialogueId + " matched";
            session.abort(detail);
            return new StartResult.Failed(Failure.NO_ENTRY, detail);
        }
        env.turn(() -> {
            if (previous != null) {
                previous.stop(EndReason.REPLACED, "Replaced by a new conversation");
            }
            active.put(request.player(), session);
            listener.onStarted(session);
        });
        if (!session.isActive()) {
            return new StartResult.Started(session);
        }
        if (resume.isPresent()) {
            session.beginResume(resume.get());
        } else {
            session.begin(target);
        }
        return new StartResult.Started(session);
    }

    public Optional<ConversationSession> session(UUID player) {
        return Optional.ofNullable(active.get(player));
    }

    public Collection<ConversationSession> sessions() {
        return List.copyOf(active.values());
    }

    public int activeCount() {
        return active.size();
    }

    public boolean end(UUID player, EndReason reason, String detail) {
        ConversationSession session = active.get(player);
        if (session == null) {
            return false;
        }
        session.stop(reason, detail);
        active.remove(player, session);
        return true;
    }

    public void endAll(EndReason reason, String detail) {
        for (ConversationSession session : new ArrayList<>(active.values())) {
            session.stop(reason, detail);
        }
        active.clear();
    }

    public void tick() {
        for (ConversationSession session : new ArrayList<>(active.values())) {
            session.tick();
        }
    }

    public void tickPaused() {
        for (ConversationSession session : new ArrayList<>(active.values())) {
            if (!session.waitsOnWorld()) {
                session.tick();
            }
        }
    }

    public boolean notifyEvent(UUID player, TbId event) {
        ConversationSession session = active.get(player);
        return session != null && session.notifyEvent(event);
    }

    private final class Relay implements SessionListener {
        @Override
        public void onEffect(ConversationSession session, ConversationEffect effect) {
            if (effect instanceof ConversationEffect.End) {
                active.remove(session.playerId(), session);
            }
            listener.onEffect(session, effect);
        }
    }
}
