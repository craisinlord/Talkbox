package com.craisinlord.talkbox.core.net.server;

import com.craisinlord.talkbox.core.net.message.ClientboundMessage;
import com.craisinlord.talkbox.core.net.message.CloseConversation;
import com.craisinlord.talkbox.core.net.message.OpenConversation;
import com.craisinlord.talkbox.core.net.message.Prompt;
import com.craisinlord.talkbox.core.net.message.PromptKind;
import com.craisinlord.talkbox.core.net.message.Sequenced;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SequenceGuard {
    private static final int NONE = -1;

    private final Map<UUID, State> players = new ConcurrentHashMap<>();

    public void begin(UUID player, UUID sessionId) {
        Objects.requireNonNull(player, "player");
        players.put(player, new State(Objects.requireNonNull(sessionId, "sessionId"), NONE, null, NONE));
    }

    public void issue(UUID player, UUID sessionId, int seq, PromptKind kind) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(kind, "kind");
        players.compute(player, (key, state) -> {
            if (state == null || !state.sessionId.equals(sessionId)) {
                throw new IllegalStateException("Prompt issued for inactive session " + sessionId);
            }
            if (seq <= state.issuedSeq || seq <= state.acceptedSeq) {
                throw new IllegalStateException("Prompt seq " + seq + " is not after " + state.issuedSeq);
            }
            return new State(state.sessionId, seq, kind, state.acceptedSeq);
        });
    }

    public void end(UUID player, UUID sessionId) {
        players.computeIfPresent(player, (key, state) -> state.sessionId.equals(sessionId) ? null : state);
    }

    public void forget(UUID player) {
        players.remove(player);
    }

    public void observe(UUID player, ClientboundMessage message) {
        if (message instanceof OpenConversation open) {
            begin(player, open.sessionId());
        } else if (message instanceof Prompt prompt) {
            issue(player, prompt.sessionId(), prompt.seq(), prompt.promptKind());
        } else if (message instanceof CloseConversation close) {
            end(player, close.sessionId());
        }
    }

    public Optional<UUID> currentSession(UUID player) {
        State state = players.get(player);
        return state == null ? Optional.empty() : Optional.of(state.sessionId);
    }

    public GuardVerdict checkSession(UUID player, UUID sessionId) {
        State state = players.get(player);
        if (state == null) {
            return GuardVerdict.NO_SESSION;
        }
        return state.sessionId.equals(sessionId) ? GuardVerdict.ACCEPTED : GuardVerdict.FOREIGN_SESSION;
    }

    public GuardVerdict accept(UUID player, Sequenced message) {
        Objects.requireNonNull(message, "message");
        GuardVerdict[] verdict = {GuardVerdict.NO_SESSION};
        players.computeIfPresent(player, (key, state) -> {
            verdict[0] = evaluate(state, message);
            if (verdict[0].accepted()) {
                return new State(state.sessionId, state.issuedSeq, state.issuedKind, message.seq());
            }
            return state;
        });
        return verdict[0];
    }

    private static GuardVerdict evaluate(State state, Sequenced message) {
        if (!state.sessionId.equals(message.sessionId())) {
            return GuardVerdict.FOREIGN_SESSION;
        }
        int seq = message.seq();
        if (seq == state.acceptedSeq) {
            return GuardVerdict.DUPLICATE;
        }
        if (state.issuedSeq == NONE) {
            return GuardVerdict.NO_PROMPT;
        }
        if (seq < state.acceptedSeq || seq < state.issuedSeq) {
            return GuardVerdict.STALE;
        }
        if (seq > state.issuedSeq) {
            return GuardVerdict.UNISSUED;
        }
        return message.answers(state.issuedKind) ? GuardVerdict.ACCEPTED : GuardVerdict.WRONG_PROMPT;
    }

    private record State(UUID sessionId, int issuedSeq, PromptKind issuedKind, int acceptedSeq) {
    }
}
