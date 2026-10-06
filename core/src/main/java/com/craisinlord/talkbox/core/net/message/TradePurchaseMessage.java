package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.trade.net.TradePurchase;
import java.util.Objects;
import java.util.UUID;

public record TradePurchaseMessage(TradePurchase payload) implements ServerboundMessage, SessionScoped {
    public TradePurchaseMessage {
        Objects.requireNonNull(payload, "payload");
    }

    @Override
    public UUID sessionId() {
        return payload.sessionId();
    }

    public static TradePurchaseMessage read(ByteReader in) throws MalformedMessageException {
        return new TradePurchaseMessage(TradePurchase.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.TRADE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onTradePurchase(sender, this);
    }
}
