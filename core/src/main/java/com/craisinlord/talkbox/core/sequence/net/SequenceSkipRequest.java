package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record SequenceSkipRequest(UUID runId) implements SequencePayload {
    public SequenceSkipRequest {
        Objects.requireNonNull(runId, "runId");
    }

    public static SequenceSkipRequest read(ByteReader in) throws MalformedMessageException {
        return new SequenceSkipRequest(in.readUuid());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(runId);
    }
}
