package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.trade.net.TradePurchaseResult;
import java.util.Objects;

public record TradePurchaseResultMessage(TradePurchaseResult payload) implements ClientboundMessage {
    public TradePurchaseResultMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static TradePurchaseResultMessage read(ByteReader in) throws MalformedMessageException {
        return new TradePurchaseResultMessage(TradePurchaseResult.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onTradePurchaseResult(this);
    }
}
