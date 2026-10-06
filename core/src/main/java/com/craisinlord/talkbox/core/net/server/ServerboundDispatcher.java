package com.craisinlord.talkbox.core.net.server;

import com.craisinlord.talkbox.core.net.ProtocolCheck;
import com.craisinlord.talkbox.core.net.frame.FrameCodec;
import com.craisinlord.talkbox.core.net.message.ClientReady;
import com.craisinlord.talkbox.core.net.message.Hello;
import com.craisinlord.talkbox.core.net.message.MessageCategory;
import com.craisinlord.talkbox.core.net.message.Sequenced;
import com.craisinlord.talkbox.core.net.message.ServerboundHandler;
import com.craisinlord.talkbox.core.net.message.ServerboundMessage;
import com.craisinlord.talkbox.core.net.message.SessionScoped;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ServerboundDispatcher {
    private final FrameCodec codec;
    private final RateLimiter rateLimiter;
    private final SequenceGuard sequenceGuard;
    private final ServerboundHandler handler;
    private final Set<UUID> handshaken = ConcurrentHashMap.newKeySet();

    public ServerboundDispatcher(FrameCodec codec, RateLimiter rateLimiter, SequenceGuard sequenceGuard,
            ServerboundHandler handler) {
        this.codec = Objects.requireNonNull(codec, "codec");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter");
        this.sequenceGuard = Objects.requireNonNull(sequenceGuard, "sequenceGuard");
        this.handler = Objects.requireNonNull(handler, "handler");
    }

    public SequenceGuard sequenceGuard() {
        return sequenceGuard;
    }

    public DispatchResult dispatch(UUID player, byte[] frame) {
        Objects.requireNonNull(player, "player");
        if (!rateLimiter.tryAcquire(player, MessageCategory.FRAME)) {
            return DispatchResult.rejected(DispatchStatus.RATE_LIMITED, MessageCategory.FRAME.name(), null);
        }
        ServerboundMessage message;
        try {
            message = codec.decodeServerbound(frame);
        } catch (MalformedMessageException e) {
            return DispatchResult.malformed(e.getMessage());
        }
        return dispatch(player, message);
    }

    public DispatchResult dispatch(UUID player, ServerboundMessage message) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(message, "message");
        if (!rateLimiter.tryAcquire(player, message.category())) {
            return DispatchResult.rejected(DispatchStatus.RATE_LIMITED, message.category().name(), message);
        }
        ProtocolCheck check = handshakeCheck(message);
        if (check != null) {
            if (!check.compatible()) {
                handshaken.remove(player);
                return DispatchResult.rejected(DispatchStatus.PROTOCOL_MISMATCH, check.reason(), message);
            }
            handshaken.add(player);
        } else if (!handshaken.contains(player)) {
            return DispatchResult.rejected(DispatchStatus.NOT_HANDSHAKEN, "Handshake required", message);
        }
        GuardVerdict verdict = guard(player, message);
        if (!verdict.accepted()) {
            return DispatchResult.sequenceRejected(message, verdict);
        }
        try {
            message.dispatch(player, handler);
        } catch (RuntimeException e) {
            return DispatchResult.handlerFailed(message, e);
        }
        return DispatchResult.accepted(message);
    }

    public boolean isHandshaken(UUID player) {
        return handshaken.contains(player);
    }

    public void forget(UUID player) {
        handshaken.remove(player);
        rateLimiter.forget(player);
        sequenceGuard.forget(player);
    }

    private GuardVerdict guard(UUID player, ServerboundMessage message) {
        if (message instanceof Sequenced sequenced) {
            return sequenceGuard.accept(player, sequenced);
        }
        if (message instanceof SessionScoped scoped) {
            return sequenceGuard.checkSession(player, scoped.sessionId());
        }
        return GuardVerdict.ACCEPTED;
    }

    private static ProtocolCheck handshakeCheck(ServerboundMessage message) {
        if (message instanceof Hello hello) {
            return hello.check();
        }
        if (message instanceof ClientReady ready) {
            return ready.check();
        }
        return null;
    }
}
