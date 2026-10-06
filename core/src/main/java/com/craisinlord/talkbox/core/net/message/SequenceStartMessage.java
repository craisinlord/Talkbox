package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import java.util.Objects;

public record SequenceStartMessage(SequenceStart payload) implements ClientboundMessage {
    public SequenceStartMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static SequenceStartMessage read(ByteReader in) throws MalformedMessageException {
        return new SequenceStartMessage(SequenceStart.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onSequenceStart(this);
    }
}
