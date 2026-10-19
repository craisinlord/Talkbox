package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.trade.OfferKind;
import java.util.List;
import java.util.Objects;

public record OfferView(
        String key,
        OfferKind kind,
        List<CostView> costs,
        List<ResultView> results,
        TextSource description,
        boolean locked,
        TextSource lockedHint,
        int remaining,
        int maxTimes) {
    public OfferView {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(kind, "kind");
        costs = List.copyOf(costs);
        results = List.copyOf(results);
        description = description == null ? TextSource.EMPTY : description;
        lockedHint = lockedHint == null ? TextSource.EMPTY : lockedHint;
        maxTimes = Math.max(0, maxTimes);
    }

    public boolean unlimited() {
        return remaining < 0;
    }

    public boolean soldOut() {
        return remaining == 0;
    }

    public boolean canAfford() {
        for (CostView cost : costs) {
            if (!cost.enough()) {
                return false;
            }
        }
        return true;
    }

    public boolean purchasable() {
        return !locked && maxTimes > 0;
    }
}
