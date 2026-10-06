package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record ProtocolMismatch(String reason) implements ClientboundMessage {
    public ProtocolMismatch {
        Objects.requireNonNull(reason, "reason");
    }

    public static ProtocolMismatch read(ByteReader in) throws MalformedMessageException {
        return new ProtocolMismatch(in.readString(NetLimits.MAX_REASON_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeString(reason, NetLimits.MAX_REASON_CHARS);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onProtocolMismatch(this);
    }
}
