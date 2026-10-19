package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record SequenceInput(UUID runId, int barrier) implements SequencePayload {
    public SequenceInput {
        Objects.requireNonNull(runId, "runId");
        if (barrier < 0 || barrier > SequenceNetLimits.MAX_BARRIERS) {
            throw new IllegalArgumentException("barrier " + barrier);
        }
    }

    public static SequenceInput read(ByteReader in) throws MalformedMessageException {
        return new SequenceInput(in.readUuid(), in.readUnsignedVarInt(SequenceNetLimits.MAX_BARRIERS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(runId);
        out.writeVarInt(barrier);
    }
}
