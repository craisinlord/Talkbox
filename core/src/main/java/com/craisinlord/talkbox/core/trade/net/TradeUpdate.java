package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.TextValues;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BinaryOperator;

public record TradeUpdate(UUID sessionId, List<OfferPayload> offers, List<TextValue> values) {
    public TradeUpdate {
        Objects.requireNonNull(sessionId, "sessionId");
        offers = OfferPayload.checkUnique(offers);
        values = TextValues.checked(values);
    }

    public TradeUpdate(UUID sessionId, List<OfferPayload> offers) {
        this(sessionId, offers, List.of());
    }

    public TradeUpdate localized(BinaryOperator<String> translator) {
        return new TradeUpdate(sessionId, offers.stream().map(offer -> offer.localized(translator, values)).toList());
    }

    public static TradeUpdate read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new TradeUpdate(
                r.readUuid(),
                r.readList(TradeNetLimits.MAX_OFFERS, OfferPayload::read),
                TextValues.read(r)), in);
    }

    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeList(offers, TradeNetLimits.MAX_OFFERS, (o, offer) -> offer.write(o));
        TextValues.write(out, values);
    }
}
