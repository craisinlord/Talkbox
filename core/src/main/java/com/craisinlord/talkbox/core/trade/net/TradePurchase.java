package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record TradePurchase(UUID sessionId, int seq, int requestId, String offerKey, int times) {
    public TradePurchase {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(offerKey, "offerKey");
        TradeNetLimits.range(seq, 0, Integer.MAX_VALUE, "seq");
        TradeNetLimits.range(requestId, 0, Integer.MAX_VALUE, "requestId");
        TradeNetLimits.range(offerKey.length(), 1, TradeNetLimits.MAX_OFFER_KEY_CHARS, "offerKey length");
        TradeNetLimits.range(times, 1, TradeNetLimits.MAX_TIMES, "times");
    }

    public static TradePurchase read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new TradePurchase(
                r.readUuid(),
                r.readUnsignedVarInt(Integer.MAX_VALUE),
                r.readUnsignedVarInt(Integer.MAX_VALUE),
                r.readString(TradeNetLimits.MAX_OFFER_KEY_CHARS),
                r.readUnsignedVarInt(TradeNetLimits.MAX_TIMES)), in);
    }

    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeVarInt(requestId);
        out.writeString(offerKey, TradeNetLimits.MAX_OFFER_KEY_CHARS);
        out.writeVarInt(times);
    }
}
