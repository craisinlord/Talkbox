package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.trade.TradeCategoryLoader;
import com.craisinlord.talkbox.core.trade.TradeCost;
import com.craisinlord.talkbox.core.trade.TradeNpcLinks;
import com.craisinlord.talkbox.core.trade.TradeOffer;
import com.craisinlord.talkbox.core.trade.TradeResult;
import com.craisinlord.talkbox.core.trade.TradeTable;
import com.craisinlord.talkbox.core.trade.currency.CurrencyProvider;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

public final class TradeCatalogs {
    private static final TradeTexts TEXTS = TradeTexts.PLAIN;

    private final CurrencyRegistry currencies;

    public TradeCatalogs(CurrencyRegistry currencies) {
        this.currencies = Objects.requireNonNull(currencies, "currencies");
    }

    public static TradeCatalogs standard() {
        return new TradeCatalogs(CurrencyRegistry.GLOBAL);
    }

    public List<CatalogTable> build(ContentSet content) {
        Map<TbId, NpcDefinition> owners = TradeNpcLinks.owners(content);
        Map<TbId, TradeTable> sorted = new TreeMap<>(content.all(TradeCategoryLoader.INSTANCE));
        List<CatalogTable> tables = new ArrayList<>();
        for (TradeTable table : sorted.values()) {
            if (tables.size() >= TradeNetLimits.MAX_CATALOG_TABLES) {
                break;
            }
            tables.add(table(table, owners.get(table.id())));
        }
        return tables;
    }

    public List<TradeCatalog> messages(ContentSet content) {
        return split(build(content), TradeNetLimits.MAX_CATALOG_MESSAGE_BYTES);
    }

    public CatalogTable table(TradeTable table, NpcDefinition npc) {
        List<CatalogOffer> offers = new ArrayList<>();
        for (TradeOffer offer : table.offers()) {
            if (offers.size() >= TradeNetLimits.MAX_OFFERS) {
                break;
            }
            if (available(offer)) {
                offers.add(offer(offer));
            }
        }
        return new CatalogTable(table.id(),
                TradeNetLimits.clip(TEXTS.text(table.title()), TradeNetLimits.MAX_TITLE_CHARS),
                TEXTS.translateKey(table.title()),
                npc == null ? null : npc.id(),
                npc == null ? null : TradeNetLimits.clip(TEXTS.text(npc.name()), TradeNetLimits.MAX_NPC_NAME_CHARS),
                npc == null ? null : TEXTS.translateKey(npc.name()),
                offers);
    }

    public CatalogOffer offer(TradeOffer offer) {
        List<CostLine> costs = new ArrayList<>();
        for (TradeCost cost : offer.costs()) {
            costs.add(costLine(cost));
        }
        List<ResultLine> results = new ArrayList<>();
        for (TradeResult result : offer.results()) {
            if (results.size() >= TradeNetLimits.MAX_RESULTS) {
                break;
            }
            results.add(resultLine(result));
        }
        TextSource description = offer.description();
        return new CatalogOffer(offer.key(), offer.kind(), costs, results,
                description.isEmpty() ? null : TradeNetLimits.clip(TEXTS.text(description), TradeNetLimits.MAX_DESCRIPTION_CHARS),
                description.isEmpty() ? null : TEXTS.translateKey(description));
    }

    public static List<TradeCatalog> split(List<CatalogTable> tables, int budget) {
        List<List<CatalogTable>> batches = new ArrayList<>();
        List<CatalogTable> batch = new ArrayList<>();
        int size = 0;
        for (CatalogTable original : tables) {
            CatalogTable table = fit(original, budget);
            int bytes = table.encodedSize();
            if (!batch.isEmpty() && (size + bytes > budget || batch.size() >= TradeNetLimits.MAX_CATALOG_TABLES)) {
                batches.add(batch);
                batch = new ArrayList<>();
                size = 0;
            }
            batch.add(table);
            size += bytes;
        }
        if (!batch.isEmpty() || batches.isEmpty()) {
            batches.add(batch);
        }
        List<TradeCatalog> messages = new ArrayList<>(batches.size());
        for (int i = 0; i < batches.size(); i++) {
            messages.add(new TradeCatalog(i == 0, i == batches.size() - 1, batches.get(i)));
        }
        return messages;
    }

    static CatalogTable fit(CatalogTable table, int budget) {
        CatalogTable current = table;
        while (!current.offers().isEmpty() && current.encodedSize() > budget) {
            current = current.withOffers(current.offers().subList(0, current.offers().size() / 2));
        }
        return current;
    }

    private boolean available(TradeOffer offer) {
        for (TbId currency : offer.currencies()) {
            if (currencies.available(currency).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private CostLine costLine(TradeCost cost) {
        if (cost instanceof TradeCost.ItemCost item) {
            return CostLine.item(item.matcher().id(), item.matcher().tag(), item.count(),
                    TradeNetLimits.clip(item.matcher().components(), TradeNetLimits.MAX_COMPONENTS_CHARS), false);
        }
        TradeCost.CurrencyCost currency = (TradeCost.CurrencyCost) cost;
        TextSource label = currencyName(currency.currency());
        return CostLine.currency(currency.currency(), currency.amount(),
                TradeNetLimits.clip(TEXTS.text(label), TradeNetLimits.MAX_LABEL_CHARS), TEXTS.translateKey(label), false);
    }

    private ResultLine resultLine(TradeResult result) {
        if (result instanceof TradeResult.ItemResult item) {
            ItemStackSpec stack = item.stack();
            return ResultLine.item(stack.item(), stack.count(), TradeNetLimits.clip(stack.components(), TradeNetLimits.MAX_COMPONENTS_CHARS));
        }
        TradeResult.CurrencyResult currency = (TradeResult.CurrencyResult) result;
        TextSource label = currencyName(currency.currency());
        return ResultLine.currency(currency.currency(), currency.amount(),
                TradeNetLimits.clip(TEXTS.text(label), TradeNetLimits.MAX_LABEL_CHARS), TEXTS.translateKey(label));
    }

    private TextSource currencyName(TbId id) {
        Optional<CurrencyProvider> provider = currencies.get(id);
        if (provider.isEmpty()) {
            return TextSource.literal(id.toString());
        }
        try {
            TextSource name = provider.get().displayName();
            return name == null ? TextSource.literal(id.toString()) : name;
        } catch (RuntimeException e) {
            return TextSource.literal(id.toString());
        }
    }
}
