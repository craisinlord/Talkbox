package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.trade.TradeCost;
import com.craisinlord.talkbox.core.trade.TradeResult;
import com.craisinlord.talkbox.core.trade.service.CostView;
import com.craisinlord.talkbox.core.trade.service.OfferView;
import com.craisinlord.talkbox.core.trade.service.PurchaseResult;
import com.craisinlord.talkbox.core.trade.service.ResultView;
import com.craisinlord.talkbox.core.trade.service.TradeView;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TradePayloads {
    private TradePayloads() {}

    public static TradeOpen open(UUID sessionId, int seq, TradeView view, TradeTexts texts) {
        TradeTexts resolver = texts == null ? TradeTexts.PLAIN : texts;
        String title = TradeNetLimits.clip(resolver.text(view.title()), TradeNetLimits.MAX_TITLE_CHARS);
        List<OfferPayload> offers = offers(view, resolver);
        return new TradeOpen(sessionId, seq, view.tradeId(), title, resolver.translateKey(view.title()), offers, resolver.values());
    }

    public static TradeUpdate update(UUID sessionId, TradeView view, TradeTexts texts) {
        TradeTexts resolver = texts == null ? TradeTexts.PLAIN : texts;
        List<OfferPayload> offers = offers(view, resolver);
        return new TradeUpdate(sessionId, offers, resolver.values());
    }

    public static TradePurchaseResult result(UUID sessionId, int requestId, PurchaseResult result) {
        return new TradePurchaseResult(sessionId, requestId,
                TradeNetLimits.clip(result.offerKey(), TradeNetLimits.MAX_OFFER_KEY_CHARS), result.success(),
                result.status().serializedName(), result.status().fallbackMessage());
    }

    public static List<OfferPayload> offers(TradeView view, TradeTexts texts) {
        List<OfferPayload> offers = new ArrayList<>();
        for (OfferView offer : view.offers()) {
            if (offers.size() >= TradeNetLimits.MAX_OFFERS) {
                break;
            }
            offers.add(offer(offer, texts));
        }
        return offers;
    }

    public static OfferPayload offer(OfferView offer, TradeTexts texts) {
        List<CostLine> costs = new ArrayList<>();
        for (CostView cost : offer.costs()) {
            costs.add(costLine(cost, texts));
        }
        List<ResultLine> results = new ArrayList<>();
        for (ResultView result : offer.results()) {
            results.add(resultLine(result, texts));
        }
        return new OfferPayload(
                offer.key(),
                offer.kind(),
                costs,
                results,
                optional(offer.description(), texts, TradeNetLimits.MAX_DESCRIPTION_CHARS),
                offer.description().isEmpty() ? null : texts.translateKey(offer.description()),
                offer.locked(),
                optional(offer.lockedHint(), texts, TradeNetLimits.MAX_HINT_CHARS),
                offer.lockedHint().isEmpty() ? null : texts.translateKey(offer.lockedHint()),
                Math.min(TradeNetLimits.MAX_STOCK, offer.remaining()),
                !offer.locked() && offer.canAfford(),
                Math.min(TradeNetLimits.MAX_TIMES, offer.maxTimes()));
    }

    private static CostLine costLine(CostView view, TradeTexts texts) {
        TradeCost cost = view.cost();
        if (cost instanceof TradeCost.ItemCost item) {
            return CostLine.item(item.matcher().id(), item.matcher().tag(), item.count(),
                    TradeNetLimits.clip(item.matcher().components(), TradeNetLimits.MAX_COMPONENTS_CHARS), view.enough());
        }
        TradeCost.CurrencyCost currency = (TradeCost.CurrencyCost) cost;
        return CostLine.currency(currency.currency(), currency.amount(),
                optional(view.label(), texts, TradeNetLimits.MAX_LABEL_CHARS), key(view.label(), texts), view.enough());
    }

    private static ResultLine resultLine(ResultView view, TradeTexts texts) {
        TradeResult result = view.result();
        if (result instanceof TradeResult.ItemResult item) {
            ItemStackSpec stack = item.stack();
            return ResultLine.item(stack.item(), stack.count(), TradeNetLimits.clip(stack.components(), TradeNetLimits.MAX_COMPONENTS_CHARS));
        }
        TradeResult.CurrencyResult currency = (TradeResult.CurrencyResult) result;
        return ResultLine.currency(currency.currency(), currency.amount(),
                optional(view.label(), texts, TradeNetLimits.MAX_LABEL_CHARS), key(view.label(), texts));
    }

    private static String optional(TextSource source, TradeTexts texts, int maxChars) {
        if (source == null || source.isEmpty()) {
            return null;
        }
        return TradeNetLimits.clip(texts.text(source), maxChars);
    }

    private static String key(TextSource source, TradeTexts texts) {
        return source == null ? null : texts.translateKey(source);
    }
}
