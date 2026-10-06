package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.sequence.net.SequenceCues;
import java.util.Objects;

public record SequenceCuesMessage(SequenceCues payload) implements ClientboundMessage {
    public SequenceCuesMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static SequenceCuesMessage read(ByteReader in) throws MalformedMessageException {
        return new SequenceCuesMessage(SequenceCues.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onSequenceCues(this);
    }
}
