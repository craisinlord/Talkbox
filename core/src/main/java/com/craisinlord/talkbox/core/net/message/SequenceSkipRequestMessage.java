package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.sequence.net.SequenceSkipRequest;
import java.util.Objects;
import java.util.UUID;

public record SequenceSkipRequestMessage(SequenceSkipRequest payload) implements ServerboundMessage {
    public SequenceSkipRequestMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public UUID runId() {
        return payload.runId();
    }

    public static SequenceSkipRequestMessage read(ByteReader in) throws MalformedMessageException {
        return new SequenceSkipRequestMessage(SequenceSkipRequest.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.SEQUENCE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onSequenceSkipRequest(sender, this);
    }
}
