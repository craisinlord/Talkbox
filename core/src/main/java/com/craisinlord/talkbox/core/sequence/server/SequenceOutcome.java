package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import java.util.Objects;
import java.util.UUID;

public record SequenceOutcome(UUID runId, UUID player, UUID sessionId, TbId sequence, SequenceEnd.Reason reason, String detail, long ticks) {
    public SequenceOutcome {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(sequence, "sequence");
        Objects.requireNonNull(reason, "reason");
        detail = detail == null ? "" : detail;
    }

    public boolean completed() {
        return reason == SequenceEnd.Reason.FINISHED || reason == SequenceEnd.Reason.SKIPPED;
    }

    public boolean standalone() {
        return sessionId == null;
    }
}
