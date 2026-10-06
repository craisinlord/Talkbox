package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import java.util.Objects;

public record SequenceEndMessage(SequenceEnd payload) implements ClientboundMessage {
    public SequenceEndMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static SequenceEndMessage read(ByteReader in) throws MalformedMessageException {
        return new SequenceEndMessage(SequenceEnd.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onSequenceEnd(this);
    }
}
