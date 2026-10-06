package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.trade.net.TradeCatalog;
import java.util.Objects;

public record TradeCatalogMessage(TradeCatalog payload) implements ClientboundMessage {
    public TradeCatalogMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static TradeCatalogMessage read(ByteReader in) throws MalformedMessageException {
        return new TradeCatalogMessage(TradeCatalog.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onTradeCatalog(this);
    }
}
