package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record TradeClose(UUID sessionId) {
    public TradeClose {
        Objects.requireNonNull(sessionId, "sessionId");
    }

    public static TradeClose read(ByteReader in) throws MalformedMessageException {
        return new TradeClose(in.readUuid());
    }

    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
    }
}
