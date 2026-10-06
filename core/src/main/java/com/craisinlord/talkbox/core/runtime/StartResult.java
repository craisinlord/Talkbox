package com.craisinlord.talkbox.core.runtime;

import java.util.Objects;
import java.util.Optional;

public sealed interface StartResult {
    enum Failure { NO_DIALOGUE, UNKNOWN_NPC, UNKNOWN_DIALOGUE, UNKNOWN_NODE, NO_ENTRY }

    record Started(ConversationSession session) implements StartResult {
        public Started {
            Objects.requireNonNull(session, "session");
        }
    }

    record Failed(Failure failure, String detail) implements StartResult {
        public Failed {
            Objects.requireNonNull(failure, "failure");
            detail = detail == null ? "" : detail;
        }
    }

    default Optional<ConversationSession> startedSession() {
        return this instanceof Started started ? Optional.of(started.session()) : Optional.empty();
    }

    default boolean isStarted() {
        return this instanceof Started;
    }
}
