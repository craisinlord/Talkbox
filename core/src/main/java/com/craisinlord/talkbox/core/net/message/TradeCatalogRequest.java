package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import java.util.UUID;

public record TradeCatalogRequest() implements ServerboundMessage {
    public static TradeCatalogRequest read(ByteReader in) {
        return new TradeCatalogRequest();
    }

    @Override
    public void write(ByteWriter out) {}

    @Override
    public MessageCategory category() {
        return MessageCategory.TRADE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onTradeCatalogRequest(sender, this);
    }
}
