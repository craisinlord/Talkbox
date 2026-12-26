package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.ActionRunner;
import com.craisinlord.talkbox.core.trade.TradeCost;
import com.craisinlord.talkbox.core.trade.TradeLimits;
import com.craisinlord.talkbox.core.trade.TradeOffer;
import com.craisinlord.talkbox.core.trade.TradeResult;
import com.craisinlord.talkbox.core.trade.TradeTable;
import com.craisinlord.talkbox.core.trade.currency.CurrencyProvider;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import com.craisinlord.talkbox.core.trade.stock.StockEntry;
import com.craisinlord.talkbox.core.trade.stock.TradeStock;
import com.craisinlord.talkbox.core.trade.stock.TradeStocks;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.world.ItemTake;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class TradeService {
    private final CurrencyRegistry currencies;

    public TradeService(CurrencyRegistry currencies) {
        this.currencies = Objects.requireNonNull(currencies, "currencies");
    }

    public static TradeService standard() {
        return new TradeService(CurrencyRegistry.GLOBAL);
    }

    public CurrencyRegistry currencies() {
        return currencies;
    }

    public TradeView view(TradeTable table, EvalContext ctx, TradeStocks stocks) {
        List<OfferView> offers = new ArrayList<>();
        for (TradeOffer offer : table.offers()) {
            offerView(table.id(), offer, ctx, stocks).ifPresent(offers::add);
        }
        return new TradeView(table.id(), table.title(), offers);
    }

    public Optional<OfferView> offerView(TbId trade, TradeOffer offer, EvalContext ctx, TradeStocks stocks) {
        if (!currenciesAvailable(offer)) {
            return Optional.empty();
        }
        boolean passes = Conditions.passes(offer.condition(), ctx);
        if (!passes && !offer.showLocked()) {
            return Optional.empty();
        }
        List<CostView> costs = new ArrayList<>();
        for (TradeCost cost : Pricing.effectiveCosts(offer, ctx)) {
            costs.add(new CostView(cost, have(cost, ctx), label(cost)));
        }
        List<ResultView> results = new ArrayList<>();
        for (TradeResult result : offer.results()) {
            results.add(new ResultView(result, label(result)));
        }
        int remaining = remaining(trade, offer, stocks, ctx.gameTime());
        int maxTimes = passes ? maxTimes(costs, remaining) : 0;
        return Optional.of(new OfferView(offer.key(), offer.kind(), costs, results, offer.description(), !passes,
                passes ? TextSource.EMPTY : offer.lockedHint(), remaining, maxTimes));
    }

    public PurchaseResult purchase(TradeTable table, String offerKey, int times, ActionContext ctx, TradeStocks stocks) {
        Optional<TradeOffer> found = offerKey == null ? Optional.empty() : table.offer(offerKey);
        if (found.isEmpty()) {
            return PurchaseResult.failure(PurchaseStatus.UNKNOWN_OFFER, offerKey, times);
        }
        TradeOffer offer = found.get();
        if (times < 1 || times > TradeLimits.MAX_TIMES) {
            return PurchaseResult.failure(PurchaseStatus.INVALID_QUANTITY, offerKey, times);
        }
        if (!currenciesAvailable(offer)) {
            return PurchaseResult.failure(PurchaseStatus.UNAVAILABLE, offerKey, times);
        }
        if (!Conditions.passes(offer.condition(), ctx)) {
            return PurchaseResult.failure(offer.showLocked() ? PurchaseStatus.LOCKED : PurchaseStatus.UNKNOWN_OFFER, offerKey, times);
        }
        long now = ctx.gameTime();
        int remaining = remaining(table.id(), offer, stocks, now);
        if (remaining >= 0 && remaining < times) {
            return PurchaseResult.failure(PurchaseStatus.OUT_OF_STOCK, offerKey, times);
        }
        List<TradeCost> total = new ArrayList<>();
        for (TradeCost cost : Pricing.effectiveCosts(offer, ctx)) {
            total.add(scaled(cost, times));
        }
        for (TradeCost cost : total) {
            if (have(cost, ctx) < cost.amount()) {
                return PurchaseResult.failure(PurchaseStatus.CANNOT_AFFORD, offerKey, times);
            }
        }
        List<String> issues = new ArrayList<>();
        if (!canGiveItems(offer, ctx, issues)) {
            return PurchaseResult.failure(PurchaseStatus.UNAVAILABLE, offerKey, times, issues);
        }
        if (!pay(total, ctx, issues)) {
            return PurchaseResult.failure(PurchaseStatus.PAYMENT_FAILED, offerKey, times, issues);
        }
        TradeStock stock = offer.stock().unlimited() ? null : stocks.forScope(offer.stock().scope());
        Optional<StockEntry> stockBefore = stock == null ? Optional.empty() : stock.entry(table.id(), offer.key());
        if (stock != null) {
            stock.record(table.id(), offer.key(), times, offer.restock(), now);
            stocks.changed(offer.stock().scope());
        }
        if (!deliver(offer, times, ctx, issues)) {
            if (stock != null) {
                stockBefore.ifPresentOrElse(entry -> stock.put(table.id(), offer.key(), entry), () -> stock.resetOffer(table.id(), offer.key()));
                stocks.changed(offer.stock().scope());
            }
            refundAll(total, ctx, issues);
            return PurchaseResult.failure(PurchaseStatus.UNAVAILABLE, offerKey, times, issues);
        }
        runActions(offer, times, ctx, issues);
        return new PurchaseResult(PurchaseStatus.SUCCESS, offerKey, times, total, issues);
    }

    public int remaining(TbId trade, TradeOffer offer, TradeStocks stocks, long now) {
        if (offer.stock().unlimited()) {
            return -1;
        }
        return stocks.forScope(offer.stock().scope()).remaining(trade, offer.key(), offer.stock(), offer.restock(), now);
    }

    private boolean pay(List<TradeCost> total, ActionContext ctx, List<String> issues) {
        List<TradeCost.CurrencyCost> withdrawn = new ArrayList<>();
        for (TradeCost cost : total) {
            if (cost instanceof TradeCost.CurrencyCost currency) {
                if (!withdraw(currency, ctx)) {
                    issues.add("Could not take " + currency);
                    refund(withdrawn, ctx, issues);
                    return false;
                }
                withdrawn.add(currency);
            }
        }
        List<ItemTake> items = itemTakes(total);
        if (!items.isEmpty() && !takeItems(items, ctx)) {
            issues.add("The inventory cannot cover every item cost at once");
            refund(withdrawn, ctx, issues);
            return false;
        }
        return true;
    }

    private static List<ItemTake> itemTakes(List<TradeCost> costs) {
        List<ItemTake> exact = new ArrayList<>();
        List<ItemTake> tags = new ArrayList<>();
        for (TradeCost cost : costs) {
            if (cost instanceof TradeCost.ItemCost item) {
                (item.matcher().tag() ? tags : exact).add(new ItemTake(item.matcher(), item.count()));
            }
        }
        exact.addAll(tags);
        return exact;
    }

    private static boolean takeItems(List<ItemTake> items, ActionContext ctx) {
        try {
            return ctx.effects().takeAllItems(items);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private boolean withdraw(TradeCost.CurrencyCost cost, ActionContext ctx) {
        try {
            Optional<CurrencyProvider> provider = currencies.available(cost.currency());
            return provider.isPresent() && provider.get().withdraw(ctx, cost.amount());
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void refund(List<TradeCost.CurrencyCost> withdrawn, ActionContext ctx, List<String> issues) {
        for (TradeCost.CurrencyCost cost : withdrawn) {
            try {
                Optional<CurrencyProvider> provider = currencies.get(cost.currency());
                if (provider.isEmpty() || !provider.get().deposit(ctx, cost.amount())) {
                    issues.add("Could not refund " + cost);
                }
            } catch (RuntimeException e) {
                issues.add("Could not refund " + cost + ": " + e.getMessage());
            }
        }
    }

    private void refundAll(List<TradeCost> paid, ActionContext ctx, List<String> issues) {
        List<TradeCost.CurrencyCost> currencyCosts = new ArrayList<>();
        for (TradeCost cost : paid) {
            if (cost instanceof TradeCost.CurrencyCost currency) {
                currencyCosts.add(currency);
            } else if (!giveBack((TradeCost.ItemCost) cost, ctx)) {
                issues.add("Could not refund " + cost);
            }
        }
        refund(currencyCosts, ctx, issues);
    }

    private static boolean giveBack(TradeCost.ItemCost cost, ActionContext ctx) {
        ItemMatcher matcher = cost.matcher();
        if (matcher.tag()) {
            return false;
        }
        try {
            return !ctx.effects().giveItem(new ItemStackSpec(matcher.id(), cost.count(), matcher.components())).isEmpty();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean canGiveItems(TradeOffer offer, ActionContext ctx, List<String> issues) {
        for (TradeResult result : offer.results()) {
            if (result instanceof TradeResult.ItemResult item && !canGive(item.stack(), ctx)) {
                issues.add("The result item " + describe(item.stack()) + " does not exist or has invalid components");
                return false;
            }
        }
        return true;
    }

    private static boolean canGive(ItemStackSpec stack, ActionContext ctx) {
        try {
            return ctx.effects().canGiveItem(stack);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String describe(ItemStackSpec stack) {
        return stack.item() + (stack.components() == null ? "" : stack.components());
    }

    private boolean deliver(TradeOffer offer, int times, ActionContext ctx, List<String> issues) {
        List<TradeCost> paidOut = new ArrayList<>();
        boolean undoable = true;
        for (TradeResult result : offer.results()) {
            if (result instanceof TradeResult.CurrencyResult currency) {
                long amount = currency.amount() * times;
                try {
                    Optional<CurrencyProvider> provider = currencies.available(currency.currency());
                    if (provider.isPresent() && provider.get().deposit(ctx, amount)) {
                        paidOut.add(new TradeCost.CurrencyCost(currency.currency(), amount));
                        continue;
                    }
                    issues.add("Could not pay out " + amount + " " + currency.currency());
                    if (undoable && pay(paidOut, ctx, issues)) {
                        return false;
                    }
                } catch (RuntimeException e) {
                    issues.add("Could not pay out " + amount + " " + currency.currency() + ": " + e.getMessage());
                }
                undoable = false;
            }
        }
        for (TradeResult result : offer.results()) {
            if (result instanceof TradeResult.ItemResult item) {
                ItemStackSpec stack = item.stack();
                try {
                    if (ctx.effects().giveItem(new ItemStackSpec(stack.item(), stack.count() * times, stack.components())).isEmpty()) {
                        issues.add("Could not give " + describe(stack));
                        if (undoable && pay(paidOut, ctx, issues)) {
                            return false;
                        }
                    }
                } catch (RuntimeException e) {
                    issues.add("Could not give " + describe(stack) + ": " + e.getMessage());
                }
                undoable = false;
            }
        }
        return true;
    }

    private static void runActions(TradeOffer offer, int times, ActionContext ctx, List<String> issues) {
        if (offer.actions().isEmpty()) {
            return;
        }
        for (int i = 0; i < times; i++) {
            try {
                ActionRunner.runToEnd(offer.actions(), ctx);
            } catch (RuntimeException e) {
                issues.add("An action of '" + offer.key() + "' failed: " + e.getMessage());
            }
        }
    }

    private long have(TradeCost cost, EvalContext ctx) {
        try {
            if (cost instanceof TradeCost.ItemCost item) {
                return Math.max(0, ctx.world().countItems(item.matcher()));
            }
            TradeCost.CurrencyCost currency = (TradeCost.CurrencyCost) cost;
            return currencies.available(currency.currency()).map(provider -> Math.max(0, provider.balance(ctx))).orElse(0L);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private boolean currenciesAvailable(TradeOffer offer) {
        for (TbId currency : offer.currencies()) {
            if (currencies.available(currency).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private TextSource label(TradeCost cost) {
        return cost instanceof TradeCost.CurrencyCost currency ? currencyName(currency.currency()) : null;
    }

    private TextSource label(TradeResult result) {
        return result instanceof TradeResult.CurrencyResult currency ? currencyName(currency.currency()) : null;
    }

    private TextSource currencyName(TbId id) {
        return currencies.get(id).map(provider -> {
            try {
                return provider.displayName();
            } catch (RuntimeException e) {
                return TextSource.literal(id.toString());
            }
        }).orElse(TextSource.literal(id.toString()));
    }

    private static TradeCost scaled(TradeCost cost, int times) {
        if (cost instanceof TradeCost.ItemCost item) {
            return new TradeCost.ItemCost(item.matcher(), item.count() * times);
        }
        TradeCost.CurrencyCost currency = (TradeCost.CurrencyCost) cost;
        return new TradeCost.CurrencyCost(currency.currency(), currency.amount() * times);
    }

    private static int maxTimes(List<CostView> costs, int remaining) {
        int max = TradeLimits.MAX_TIMES;
        if (remaining >= 0) {
            max = Math.min(max, remaining);
        }
        for (CostView cost : costs) {
            max = Math.min(max, cost.maxTimes());
        }
        return Math.max(0, max);
    }
}
