package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.trade.net.TradeUpdate;
import java.util.Objects;

public record TradeUpdateMessage(TradeUpdate payload) implements ClientboundMessage {
    public TradeUpdateMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static TradeUpdateMessage read(ByteReader in) throws MalformedMessageException {
        return new TradeUpdateMessage(TradeUpdate.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onTradeUpdate(this);
    }
}
