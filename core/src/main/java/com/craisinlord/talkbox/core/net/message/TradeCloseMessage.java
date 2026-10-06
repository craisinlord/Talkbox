package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.trade.net.TradeClose;
import java.util.Objects;

public record TradeCloseMessage(TradeClose payload) implements ClientboundMessage {
    public TradeCloseMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static TradeCloseMessage read(ByteReader in) throws MalformedMessageException {
        return new TradeCloseMessage(TradeClose.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onTradeClose(this);
    }
}
