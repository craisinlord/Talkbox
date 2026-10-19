package com.craisinlord.talkbox.core.trade.client;

import com.craisinlord.talkbox.core.trade.OfferKind;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import java.util.List;

public record TradeRow(
        int index,
        String key,
        OfferKind kind,
        boolean selected,
        boolean locked,
        boolean affordable,
        boolean soldOut,
        int stock,
        List<CostLine> costs,
        List<ResultLine> results,
        String description,
        String descriptionKey,
        String hint,
        String hintKey) {
    public TradeRow {
        costs = List.copyOf(costs);
        results = List.copyOf(results);
    }

    public boolean dimmed() {
        return locked || soldOut || !affordable;
    }
}
