package com.craisinlord.talkbox.core.trade.client;

import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.OfferPayload;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import java.util.List;
import java.util.Objects;

public record TradeDetails(OfferPayload offer, int quantity, int maxQuantity, List<CostLine> totalCosts, List<ResultLine> totalResults,
        boolean canPurchase) {
    public TradeDetails {
        Objects.requireNonNull(offer, "offer");
        totalCosts = List.copyOf(totalCosts);
        totalResults = List.copyOf(totalResults);
    }
}
