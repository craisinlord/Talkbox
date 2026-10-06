package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.trade.net.TradeOpen;
import java.util.Objects;

public record TradeOpenMessage(TradeOpen payload) implements ClientboundMessage {
    public TradeOpenMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static TradeOpenMessage read(ByteReader in) throws MalformedMessageException {
        return new TradeOpenMessage(TradeOpen.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onTradeOpen(this);
    }
}
