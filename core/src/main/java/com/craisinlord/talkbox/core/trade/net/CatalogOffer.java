package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.trade.OfferKind;
import java.util.List;
import java.util.Objects;

public record CatalogOffer(String key, OfferKind kind, List<CostLine> costs, List<ResultLine> results, String description,
        String descriptionKey) {
    public CatalogOffer {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(kind, "kind");
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Offer key must not be empty");
        }
        costs = List.copyOf(costs);
        results = List.copyOf(results);
        TradeNetLimits.range(costs.size(), 1, TradeNetLimits.MAX_COSTS, "costs");
        TradeNetLimits.range(results.size(), 0, TradeNetLimits.MAX_RESULTS, "results");
    }

    public static CatalogOffer read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new CatalogOffer(
                r.readString(TradeNetLimits.MAX_OFFER_KEY_CHARS),
                r.readEnum(OfferKind.class),
                r.readList(TradeNetLimits.MAX_COSTS, CostLine::read),
                r.readList(TradeNetLimits.MAX_RESULTS, ResultLine::read),
                r.readNullableString(TradeNetLimits.MAX_DESCRIPTION_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS)), in);
    }

    public void write(ByteWriter out) {
        out.writeString(key, TradeNetLimits.MAX_OFFER_KEY_CHARS);
        out.writeEnum(kind);
        out.writeList(costs, TradeNetLimits.MAX_COSTS, (o, line) -> line.write(o));
        out.writeList(results, TradeNetLimits.MAX_RESULTS, (o, line) -> line.write(o));
        out.writeNullableString(description, TradeNetLimits.MAX_DESCRIPTION_CHARS);
        out.writeNullableString(descriptionKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
    }
}
