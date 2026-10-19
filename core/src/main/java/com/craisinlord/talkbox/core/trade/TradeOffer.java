package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record TradeOffer(
        String key,
        OfferKind kind,
        List<TradeCost> costs,
        List<TradeResult> results,
        List<Action> actions,
        TextSource description,
        Condition condition,
        boolean showLocked,
        TextSource lockedHint,
        StockLimit stock,
        Restock restock,
        List<PriceModifier> modifiers) {
    public TradeOffer {
        Objects.requireNonNull(key, "key");
        kind = kind == null ? OfferKind.BUY : kind;
        costs = List.copyOf(costs);
        if (costs.size() < TradeLimits.MIN_COSTS || costs.size() > TradeLimits.MAX_COSTS) {
            throw new IllegalArgumentException("An offer needs " + TradeLimits.MIN_COSTS + ".." + TradeLimits.MAX_COSTS + " costs");
        }
        results = List.copyOf(results);
        actions = List.copyOf(actions);
        description = description == null ? TextSource.EMPTY : description;
        condition = condition == null ? Condition.ALWAYS : condition;
        lockedHint = lockedHint == null ? TextSource.EMPTY : lockedHint;
        stock = stock == null ? StockLimit.UNLIMITED : stock;
        restock = restock == null ? Restock.NEVER : restock;
        modifiers = List.copyOf(modifiers);
    }

    public static Builder builder(String key) {
        return new Builder(key);
    }

    public List<TbId> currencies() {
        List<TbId> ids = new ArrayList<>();
        for (TradeCost cost : costs) {
            if (cost instanceof TradeCost.CurrencyCost currency && !ids.contains(currency.currency())) {
                ids.add(currency.currency());
            }
        }
        for (TradeResult result : results) {
            if (result instanceof TradeResult.CurrencyResult currency && !ids.contains(currency.currency())) {
                ids.add(currency.currency());
            }
        }
        return ids;
    }

    public static final class Builder {
        private final String key;
        private OfferKind kind = OfferKind.BUY;
        private final List<TradeCost> costs = new ArrayList<>();
        private final List<TradeResult> results = new ArrayList<>();
        private final List<Action> actions = new ArrayList<>();
        private TextSource description = TextSource.EMPTY;
        private Condition condition = Condition.ALWAYS;
        private boolean showLocked;
        private TextSource lockedHint = TextSource.EMPTY;
        private StockLimit stock = StockLimit.UNLIMITED;
        private Restock restock = Restock.NEVER;
        private final List<PriceModifier> modifiers = new ArrayList<>();

        private Builder(String key) {
            this.key = Objects.requireNonNull(key, "key");
        }

        public Builder kind(OfferKind kind) {
            this.kind = kind;
            return this;
        }

        public Builder cost(TradeCost cost) {
            costs.add(Objects.requireNonNull(cost, "cost"));
            return this;
        }

        public Builder result(TradeResult result) {
            results.add(Objects.requireNonNull(result, "result"));
            return this;
        }

        public Builder action(Action action) {
            actions.add(Objects.requireNonNull(action, "action"));
            return this;
        }

        public Builder description(TextSource description) {
            this.description = description;
            return this;
        }

        public Builder condition(Condition condition, boolean showLocked, TextSource lockedHint) {
            this.condition = condition;
            this.showLocked = showLocked;
            this.lockedHint = lockedHint;
            return this;
        }

        public Builder stock(StockLimit stock) {
            this.stock = stock;
            return this;
        }

        public Builder restock(Restock restock) {
            this.restock = restock;
            return this;
        }

        public Builder modifier(PriceModifier modifier) {
            modifiers.add(Objects.requireNonNull(modifier, "modifier"));
            return this;
        }

        public TradeOffer build() {
            return new TradeOffer(key, kind, costs, results, actions, description, condition, showLocked, lockedHint, stock, restock, modifiers);
        }
    }
}
