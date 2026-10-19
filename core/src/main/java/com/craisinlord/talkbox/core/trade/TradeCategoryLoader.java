package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.CategoryLoader;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.Optional;

public final class TradeCategoryLoader implements CategoryLoader<TradeTable> {
    public static final TradeCategoryLoader INSTANCE = new TradeCategoryLoader(CurrencyRegistry.GLOBAL);

    private final CurrencyRegistry currencies;

    public TradeCategoryLoader(CurrencyRegistry currencies) {
        this.currencies = Objects.requireNonNull(currencies, "currencies");
    }

    public static Optional<TradeTable> find(ContentSet content, TbId id) {
        return content.get(INSTANCE, id);
    }

    @Override
    public String category() {
        return ContentCategories.TRADE;
    }

    @Override
    public Class<TradeTable> type() {
        return TradeTable.class;
    }

    @Override
    public TradeTable parse(JsonObject json, ParseContext ctx, LogicReader logic) throws ContentException {
        TbId id = ctx.file();
        if (id == null) {
            throw ctx.fail("A trade table needs a file id");
        }
        return new TradeParser(logic).parse(id, json, ctx);
    }

    @Override
    public void validate(TradeTable table, ContentSet content, ParseContext ctx) {
        for (int i = 0; i < table.offers().size(); i++) {
            TradeOffer offer = table.offers().get(i);
            ParseContext at = ctx.at("offers").at(i);
            for (TbId currency : offer.currencies()) {
                if (!currencies.contains(currency)) {
                    at.warn("Unknown currency '" + currency + "'; offer '" + offer.key() + "' stays hidden until a mod provides it");
                }
            }
            if (offer.kind() == OfferKind.SELL && offer.costs().stream().allMatch(c -> c instanceof TradeCost.CurrencyCost)) {
                at.warn("Sell offer '" + offer.key() + "' takes no items from the player");
            }
        }
        TradeNpcLinks.lintTierPrices(table, content, ctx);
    }
}
