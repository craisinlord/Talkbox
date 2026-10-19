package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record TradePurchaseResult(UUID sessionId, int requestId, String offerKey, boolean success, String reason, String message) {
    public TradePurchaseResult {
        Objects.requireNonNull(sessionId, "sessionId");
        TradeNetLimits.range(requestId, 0, Integer.MAX_VALUE, "requestId");
        offerKey = offerKey == null ? "" : offerKey;
        reason = reason == null ? "" : reason;
    }

    public static TradePurchaseResult read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new TradePurchaseResult(
                r.readUuid(),
                r.readUnsignedVarInt(Integer.MAX_VALUE),
                r.readString(TradeNetLimits.MAX_OFFER_KEY_CHARS),
                r.readBoolean(),
                r.readString(TradeNetLimits.MAX_REASON_CHARS),
                r.readNullableString(TradeNetLimits.MAX_MESSAGE_CHARS)), in);
    }

    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(requestId);
        out.writeString(offerKey, TradeNetLimits.MAX_OFFER_KEY_CHARS);
        out.writeBoolean(success);
        out.writeString(reason, TradeNetLimits.MAX_REASON_CHARS);
        out.writeNullableString(message, TradeNetLimits.MAX_MESSAGE_CHARS);
    }
}
