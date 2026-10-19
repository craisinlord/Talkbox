package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record TradeView(TbId tradeId, TextSource title, List<OfferView> offers) {
    public TradeView {
        Objects.requireNonNull(tradeId, "tradeId");
        title = title == null ? TextSource.EMPTY : title;
        offers = List.copyOf(offers);
    }

    public Optional<OfferView> offer(String key) {
        return offers.stream().filter(offer -> offer.key().equals(key)).findFirst();
    }
}
