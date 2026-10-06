package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.sequence.net.SequenceMusic;
import java.util.Objects;

public record SequenceMusicMessage(SequenceMusic payload) implements ClientboundMessage {
    public SequenceMusicMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static SequenceMusicMessage read(ByteReader in) throws MalformedMessageException {
        return new SequenceMusicMessage(SequenceMusic.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onSequenceMusic(this);
    }
}
