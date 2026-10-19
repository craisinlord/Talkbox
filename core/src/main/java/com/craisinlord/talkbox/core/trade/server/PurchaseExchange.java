package com.craisinlord.talkbox.core.trade.server;

import com.craisinlord.talkbox.core.trade.net.TradePurchaseResult;
import com.craisinlord.talkbox.core.trade.net.TradeUpdate;
import com.craisinlord.talkbox.core.trade.service.PurchaseResult;
import java.util.Objects;
import java.util.Optional;

public record PurchaseExchange(Outcome outcome, PurchaseResult purchase, Optional<TradePurchaseResult> reply, Optional<TradeUpdate> update) {
    public enum Outcome {
        PROCESSED,
        DUPLICATE,
        REJECTED
    }

    public PurchaseExchange {
        Objects.requireNonNull(outcome, "outcome");
        reply = reply == null ? Optional.empty() : reply;
        update = update == null ? Optional.empty() : update;
    }

    public boolean success() {
        return purchase != null && purchase.success();
    }
}
