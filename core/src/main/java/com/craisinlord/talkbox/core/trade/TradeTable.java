package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record TradeTable(int format, TbId id, TextSource title, List<TradeOffer> offers) {
    public TradeTable {
        Objects.requireNonNull(id, "id");
        title = title == null ? TextSource.EMPTY : title;
        offers = List.copyOf(offers);
        Set<String> keys = new HashSet<>();
        for (TradeOffer offer : offers) {
            if (!keys.add(offer.key())) {
                throw new IllegalArgumentException("Duplicate offer key '" + offer.key() + "'");
            }
        }
    }

    public static TradeTable of(TbId id, TextSource title, List<TradeOffer> offers) {
        return new TradeTable(TradeLimits.CURRENT_FORMAT, id, title, offers);
    }

    public Optional<TradeOffer> offer(String key) {
        for (TradeOffer offer : offers) {
            if (offer.key().equals(key)) {
                return Optional.of(offer);
            }
        }
        return Optional.empty();
    }
}
