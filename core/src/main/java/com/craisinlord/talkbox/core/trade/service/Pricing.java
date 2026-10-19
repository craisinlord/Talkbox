package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.trade.PriceModifier;
import com.craisinlord.talkbox.core.trade.TradeCost;
import com.craisinlord.talkbox.core.trade.TradeOffer;
import java.util.ArrayList;
import java.util.List;

public final class Pricing {
    private Pricing() {}

    public static List<TradeCost> effectiveCosts(TradeOffer offer, EvalContext ctx) {
        List<PriceModifier> active = activeModifiers(offer, ctx);
        List<TradeCost> costs = new ArrayList<>(offer.costs().size());
        for (TradeCost cost : offer.costs()) {
            merge(costs, active.isEmpty() ? cost : cost.withAmount(apply(cost.amount(), active)));
        }
        return costs;
    }

    private static void merge(List<TradeCost> costs, TradeCost next) {
        for (int i = 0; i < costs.size(); i++) {
            TradeCost existing = costs.get(i);
            if (sameKind(existing, next)) {
                costs.set(i, existing.withAmount(existing.amount() + next.amount()));
                return;
            }
        }
        costs.add(next);
    }

    private static boolean sameKind(TradeCost a, TradeCost b) {
        if (a instanceof TradeCost.ItemCost itemA && b instanceof TradeCost.ItemCost itemB) {
            return itemA.matcher().equals(itemB.matcher());
        }
        if (a instanceof TradeCost.CurrencyCost currencyA && b instanceof TradeCost.CurrencyCost currencyB) {
            return currencyA.currency().equals(currencyB.currency());
        }
        return false;
    }

    public static List<PriceModifier> activeModifiers(TradeOffer offer, EvalContext ctx) {
        List<PriceModifier> active = new ArrayList<>();
        for (PriceModifier modifier : offer.modifiers()) {
            if (Conditions.passes(modifier.condition(), ctx)) {
                active.add(modifier);
            }
        }
        return active;
    }

    public static long apply(long base, List<PriceModifier> modifiers) {
        double price = base;
        for (PriceModifier modifier : modifiers) {
            price = modifier.apply(price);
        }
        if (!Double.isFinite(price) || price < 1) {
            return 1;
        }
        double rounded = Math.floor(price + 0.5 + 1e-9);
        return rounded >= Long.MAX_VALUE ? Long.MAX_VALUE : Math.max(1, (long) rounded);
    }
}
