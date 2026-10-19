package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.trade.TradeCost;
import java.util.Objects;

public record CostView(TradeCost cost, long have, TextSource label) {
    public CostView {
        Objects.requireNonNull(cost, "cost");
        have = Math.max(0, have);
    }

    public boolean enough() {
        return have >= cost.amount();
    }

    public int maxTimes() {
        long times = have / cost.amount();
        return (int) Math.min(Integer.MAX_VALUE, times);
    }
}
