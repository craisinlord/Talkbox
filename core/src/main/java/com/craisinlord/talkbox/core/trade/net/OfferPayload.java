package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.text.TextValue;
import com.craisinlord.talkbox.core.trade.OfferKind;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BinaryOperator;

public record OfferPayload(
        String key,
        OfferKind kind,
        List<CostLine> costs,
        List<ResultLine> results,
        String description,
        String descriptionKey,
        boolean locked,
        String hint,
        String hintKey,
        int stock,
        boolean affordable,
        int maxTimes) {
    public OfferPayload {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(kind, "kind");
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Offer key must not be empty");
        }
        costs = List.copyOf(costs);
        results = List.copyOf(results);
        TradeNetLimits.range(costs.size(), 1, TradeNetLimits.MAX_COSTS, "costs");
        TradeNetLimits.range(results.size(), 0, TradeNetLimits.MAX_RESULTS, "results");
        TradeNetLimits.range(stock, -1, TradeNetLimits.MAX_STOCK, "stock");
        TradeNetLimits.range(maxTimes, 0, TradeNetLimits.MAX_TIMES, "maxTimes");
    }

    OfferPayload localized(BinaryOperator<String> translator, List<TextValue> values) {
        return new OfferPayload(key, kind, costs, results,
                description == null ? null : ValueTags.localize(translator, descriptionKey, description, values), null, locked,
                hint == null ? null : ValueTags.localize(translator, hintKey, hint, values), null, stock, affordable, maxTimes);
    }

    public boolean unlimited() {
        return stock < 0;
    }

    public boolean soldOut() {
        return stock == 0;
    }

    public boolean purchasable() {
        return !locked && maxTimes > 0;
    }

    public static OfferPayload read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new OfferPayload(
                r.readString(TradeNetLimits.MAX_OFFER_KEY_CHARS),
                r.readEnum(OfferKind.class),
                r.readList(TradeNetLimits.MAX_COSTS, CostLine::read),
                r.readList(TradeNetLimits.MAX_RESULTS, ResultLine::read),
                r.readNullableString(TradeNetLimits.MAX_DESCRIPTION_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS),
                r.readBoolean(),
                r.readNullableString(TradeNetLimits.MAX_HINT_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS),
                r.readSignedVarInt(),
                r.readBoolean(),
                r.readUnsignedVarInt(TradeNetLimits.MAX_TIMES)), in);
    }

    public void write(ByteWriter out) {
        out.writeString(key, TradeNetLimits.MAX_OFFER_KEY_CHARS);
        out.writeEnum(kind);
        out.writeList(costs, TradeNetLimits.MAX_COSTS, (o, line) -> line.write(o));
        out.writeList(results, TradeNetLimits.MAX_RESULTS, (o, line) -> line.write(o));
        out.writeNullableString(description, TradeNetLimits.MAX_DESCRIPTION_CHARS);
        out.writeNullableString(descriptionKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeBoolean(locked);
        out.writeNullableString(hint, TradeNetLimits.MAX_HINT_CHARS);
        out.writeNullableString(hintKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeSignedVarInt(stock);
        out.writeBoolean(affordable);
        out.writeVarInt(maxTimes);
    }

    static List<OfferPayload> checkUnique(List<OfferPayload> offers) {
        List<OfferPayload> copy = List.copyOf(offers);
        TradeNetLimits.range(copy.size(), 0, TradeNetLimits.MAX_OFFERS, "offers");
        Set<String> keys = new HashSet<>();
        for (OfferPayload offer : copy) {
            if (!keys.add(offer.key())) {
                throw new IllegalArgumentException("Duplicate offer key '" + offer.key() + "'");
            }
        }
        return copy;
    }
}
