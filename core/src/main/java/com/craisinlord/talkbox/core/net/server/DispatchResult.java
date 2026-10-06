package com.craisinlord.talkbox.core.net.server;

import com.craisinlord.talkbox.core.net.message.ServerboundMessage;
import java.util.Objects;
import java.util.Optional;

public final class DispatchResult {
    private final DispatchStatus status;
    private final String detail;
    private final ServerboundMessage message;
    private final GuardVerdict verdict;
    private final RuntimeException error;

    private DispatchResult(DispatchStatus status, String detail, ServerboundMessage message, GuardVerdict verdict,
            RuntimeException error) {
        this.status = Objects.requireNonNull(status, "status");
        this.detail = Objects.requireNonNull(detail, "detail");
        this.message = message;
        this.verdict = verdict;
        this.error = error;
    }

    public static DispatchResult accepted(ServerboundMessage message) {
        return new DispatchResult(DispatchStatus.ACCEPTED, "", message, null, null);
    }

    public static DispatchResult malformed(String detail) {
        return new DispatchResult(DispatchStatus.MALFORMED, detail, null, null, null);
    }

    public static DispatchResult rejected(DispatchStatus status, String detail, ServerboundMessage message) {
        return new DispatchResult(status, detail, message, null, null);
    }

    public static DispatchResult sequenceRejected(ServerboundMessage message, GuardVerdict verdict) {
        return new DispatchResult(DispatchStatus.SEQUENCE_REJECTED, verdict.name(), message, verdict, null);
    }

    public static DispatchResult handlerFailed(ServerboundMessage message, RuntimeException error) {
        return new DispatchResult(DispatchStatus.HANDLER_FAILED, String.valueOf(error.getMessage()), message, null,
                error);
    }

    public DispatchStatus status() {
        return status;
    }

    public boolean accepted() {
        return status.accepted();
    }

    public String detail() {
        return detail;
    }

    public Optional<ServerboundMessage> message() {
        return Optional.ofNullable(message);
    }

    public Optional<GuardVerdict> verdict() {
        return Optional.ofNullable(verdict);
    }

    public Optional<RuntimeException> error() {
        return Optional.ofNullable(error);
    }

    @Override
    public String toString() {
        return "DispatchResult[" + status + (detail.isEmpty() ? "" : ": " + detail) + "]";
    }
}
