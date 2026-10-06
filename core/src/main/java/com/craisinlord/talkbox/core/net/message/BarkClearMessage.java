package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.bark.net.BarkClear;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record BarkClearMessage(BarkClear payload) implements ClientboundMessage {
    public BarkClearMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static BarkClearMessage read(ByteReader in) throws MalformedMessageException {
        return new BarkClearMessage(BarkClear.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onBarkClear(this);
    }
}
