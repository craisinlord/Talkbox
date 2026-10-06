package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.bark.net.BarkShow;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record BarkShowMessage(BarkShow payload) implements ClientboundMessage {
    public BarkShowMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static BarkShowMessage read(ByteReader in) throws MalformedMessageException {
        return new BarkShowMessage(BarkShow.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onBarkShow(this);
    }
}
