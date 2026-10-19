package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record SequenceEnd(UUID runId, Reason reason) implements SequencePayload {
    public enum Reason { FINISHED, SKIPPED, CANCELLED, ERROR }

    public SequenceEnd {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(reason, "reason");
    }

    public static SequenceEnd read(ByteReader in) throws MalformedMessageException {
        return new SequenceEnd(in.readUuid(), in.readEnum(Reason.class));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(runId);
        out.writeEnum(reason);
    }
}
