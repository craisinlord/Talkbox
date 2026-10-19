package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.relationship.logic.AffinityTierCondition;
import com.craisinlord.talkbox.core.relationship.logic.ReputationTierCondition;
import com.craisinlord.talkbox.core.trade.currency.CurrencyIds;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TradeParser {
    public static final int MAX_KEY_CHARS = 128;
    private static final String MINECRAFT = "minecraft";
    public static final int MAX_TIER_PRICES = 32;
    private static final String[] TABLE_FIELDS = {JsonFields.SCHEMA, "format", "title", "offers", "affinity_prices", "affinity_npc", "reputation_prices"};
    private static final String[] OFFER_FIELDS = {
        "key", "kind", "costs", "results", "actions", "description", "if", "show_locked", "locked_hint", "stock", "restock",
        "price_modifiers", "affinity_prices", "affinity_npc", "reputation_prices"
    };

    private record TierPrices(Map<String, Double> affinity, TbId npc, TbId faction, Map<String, Double> reputation) {
        static final TierPrices NONE = new TierPrices(null, null, null, null);

        TierPrices over(TierPrices base) {
            return new TierPrices(affinity != null ? affinity : base.affinity, npc != null ? npc : base.npc,
                    reputation != null ? faction : base.faction, reputation != null ? reputation : base.reputation);
        }

        List<PriceModifier> modifiers() {
            List<PriceModifier> modifiers = new ArrayList<>();
            if (affinity != null) {
                affinity.forEach((tier, multiplier) -> modifiers.add(PriceModifier.multiply(AffinityTierCondition.exactly(npc, tier), multiplier)));
            }
            if (reputation != null && faction != null) {
                reputation.forEach((tier, multiplier) -> modifiers.add(PriceModifier.multiply(ReputationTierCondition.exactly(faction, tier), multiplier)));
            }
            return modifiers;
        }
    }

    private final LogicReader logic;

    public TradeParser(LogicReader logic) {
        this.logic = logic == null ? LogicReader.REGISTRIES : logic;
    }

    public TradeTable parse(TbId id, JsonObject json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, TABLE_FIELDS);
        int format = format(fields);
        TextSource title = fields.has("title") ? fields.requireText("title") : TextSource.EMPTY;
        JsonArray array = fields.optArray("offers");
        if (array == null) {
            throw JsonFields.missing("offers", ctx);
        }
        ParseContext offersCtx = fields.at("offers");
        if (array.size() > TradeLimits.MAX_OFFERS) {
            throw offersCtx.fail("A trade table can have at most " + TradeLimits.MAX_OFFERS + " offers but has " + array.size());
        }
        if (array.isEmpty()) {
            offersCtx.warn("This trade table has no offers");
        }
        TierPrices tablePrices = tierPrices(fields);
        List<TradeOffer> offers = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = offersCtx.at(i);
            TradeOffer offer = offer(array.get(i), at, tablePrices);
            if (!keys.add(offer.key())) {
                throw at.at("key").fail("Duplicate offer key '" + offer.key() + "'");
            }
            offers.add(offer);
        }
        fields.finish();
        return new TradeTable(format, id, title, offers);
    }

    private static int format(ContentFields fields) throws ContentException {
        if (!fields.has("format")) {
            fields.ctx().info("Missing \"format\"; assuming " + TradeLimits.CURRENT_FORMAT);
            return TradeLimits.CURRENT_FORMAT;
        }
        int format = JsonFields.asInt(fields.get("format"), 1, fields.at("format"));
        if (format > TradeLimits.CURRENT_FORMAT) {
            throw fields.at("format").fail("Trade format " + format + " is newer than supported (" + TradeLimits.CURRENT_FORMAT + ")");
        }
        return format;
    }

    private TradeOffer offer(JsonElement json, ParseContext ctx, TierPrices tablePrices) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, OFFER_FIELDS);
        String key = Keys.requireValid(fields.requireString("key"), "offer key", fields.at("key"));
        if (key.length() > MAX_KEY_CHARS) {
            throw fields.at("key").fail("Offer keys can be at most " + MAX_KEY_CHARS + " characters");
        }
        TradeOffer.Builder builder = TradeOffer.builder(key).kind(kind(fields));
        for (TradeCost cost : costs(fields)) {
            builder.cost(cost);
        }
        for (TradeResult result : results(fields)) {
            builder.result(result);
        }
        fields.actions("actions", logic).forEach(builder::action);
        builder.description(fields.optText("description"));
        Condition condition = fields.condition("if", logic);
        boolean showLocked = fields.optBool("show_locked", false);
        TextSource hint = fields.optText("locked_hint");
        if (showLocked && !fields.has("if")) {
            fields.at("show_locked").warn("\"show_locked\" has no effect without \"if\"");
        }
        if (hint != null && !showLocked) {
            fields.at("locked_hint").warn("\"locked_hint\" is only shown together with \"show_locked\": true");
        }
        builder.condition(condition, showLocked, hint);
        StockLimit stock = stock(fields);
        Restock restock = restock(fields);
        if (stock.unlimited() && restock.kind() != Restock.Kind.NEVER) {
            fields.at("restock").warn("\"restock\" has no effect without a \"stock\" limit");
        }
        builder.stock(stock).restock(restock);
        modifiers(fields).forEach(builder::modifier);
        tierPrices(fields).over(tablePrices).modifiers().forEach(builder::modifier);
        TradeOffer offer = builder.build();
        if (offer.results().isEmpty() && offer.actions().isEmpty()) {
            ctx.warn("Offer '" + key + "' gives nothing: add \"results\" or \"actions\"");
        }
        fields.finish();
        return offer;
    }

    private static OfferKind kind(ContentFields fields) throws ContentException {
        String name = fields.optString("kind");
        if (name == null) {
            return OfferKind.BUY;
        }
        return OfferKind.byName(name).orElseThrow(() -> fields.at("kind").fail("Unknown offer kind '" + name + "' (buy or sell)"));
    }

    private static List<TradeCost> costs(ContentFields fields) throws ContentException {
        JsonElement element = fields.require("costs");
        ParseContext ctx = fields.at("costs");
        List<TradeCost> costs = new ArrayList<>();
        if (!element.isJsonArray()) {
            costs.add(cost(element, ctx));
            return costs;
        }
        JsonArray array = element.getAsJsonArray();
        if (array.size() < TradeLimits.MIN_COSTS || array.size() > TradeLimits.MAX_COSTS) {
            throw ctx.fail("An offer needs " + TradeLimits.MIN_COSTS + " to " + TradeLimits.MAX_COSTS + " costs but has " + array.size());
        }
        for (int i = 0; i < array.size(); i++) {
            costs.add(cost(array.get(i), ctx.at(i)));
        }
        return costs;
    }

    static TradeCost cost(JsonElement element, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(element)) {
            return new TradeCost.ItemCost(matcher(element.getAsString(), ctx), 1);
        }
        JsonObject obj = JsonFields.object(element, ctx);
        if (obj.has("currency") || obj.has(CurrencyIds.ANTCOINS_SHORTHAND)) {
            ContentFields fields = ContentFields.of(obj, ctx, "currency", "amount", CurrencyIds.ANTCOINS_SHORTHAND);
            TradeCost.CurrencyCost cost = new TradeCost.CurrencyCost(currencyId(fields), currencyAmount(fields));
            fields.finish();
            return cost;
        }
        ContentFields fields = ContentFields.of(obj, ctx, "item", "tag", "count", "components");
        boolean hasItem = fields.has("item");
        if (hasItem == fields.has("tag")) {
            throw ctx.fail("Give exactly one of \"item\", \"tag\" or \"currency\"");
        }
        String field = hasItem ? "item" : "tag";
        String text = fields.requireString(field);
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        ItemMatcher matcher = new ItemMatcher(itemId(text, fields.at(field)), !hasItem, components(fields));
        int count = fields.has("count")
                ? JsonFields.asInt(fields.get("count"), 1, TradeLimits.MAX_COST_COUNT, fields.at("count"))
                : 1;
        fields.finish();
        return new TradeCost.ItemCost(matcher, count);
    }

    private static List<TradeResult> results(ContentFields fields) throws ContentException {
        List<TradeResult> results = new ArrayList<>();
        if (!fields.has("results")) {
            return results;
        }
        JsonElement element = fields.get("results");
        ParseContext ctx = fields.at("results");
        if (!element.isJsonArray()) {
            results.add(result(element, ctx));
            return results;
        }
        JsonArray array = element.getAsJsonArray();
        if (array.size() > TradeLimits.MAX_RESULTS) {
            throw ctx.fail("An offer can have at most " + TradeLimits.MAX_RESULTS + " results but has " + array.size());
        }
        for (int i = 0; i < array.size(); i++) {
            results.add(result(array.get(i), ctx.at(i)));
        }
        return results;
    }

    static TradeResult result(JsonElement element, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(element)) {
            String text = element.getAsString().trim();
            if (text.startsWith("#")) {
                throw ctx.fail("A result must be an item, not a tag");
            }
            return new TradeResult.ItemResult(ItemStackSpec.of(itemId(text, ctx), 1));
        }
        JsonObject obj = JsonFields.object(element, ctx);
        if (obj.has("currency") || obj.has(CurrencyIds.ANTCOINS_SHORTHAND)) {
            ContentFields fields = ContentFields.of(obj, ctx, "currency", "amount", CurrencyIds.ANTCOINS_SHORTHAND);
            TradeResult.CurrencyResult result = new TradeResult.CurrencyResult(currencyId(fields), currencyAmount(fields));
            fields.finish();
            return result;
        }
        ContentFields fields = ContentFields.of(obj, ctx, "item", "count", "components");
        String text = fields.requireString("item").trim();
        if (text.startsWith("#")) {
            throw fields.at("item").fail("A result must be an item, not a tag");
        }
        int count = fields.has("count")
                ? JsonFields.asInt(fields.get("count"), 1, TradeLimits.MAX_COST_COUNT, fields.at("count"))
                : 1;
        ItemStackSpec stack = new ItemStackSpec(itemId(text, fields.at("item")), count, components(fields));
        fields.finish();
        return new TradeResult.ItemResult(stack);
    }

    private static TbId currencyId(ContentFields fields) throws ContentException {
        boolean shorthand = fields.has(CurrencyIds.ANTCOINS_SHORTHAND);
        if (shorthand && (fields.has("currency") || fields.has("amount"))) {
            throw fields.ctx().fail("Use either {\"antcoins\": n} or {\"currency\": id, \"amount\": n}, not both");
        }
        if (shorthand) {
            return CurrencyIds.ANTCOINS;
        }
        String text = fields.requireString("currency").trim();
        TbId id = TbId.tryParse(text, TbId.DEFAULT_NAMESPACE);
        if (id == null) {
            throw fields.at("currency").fail("Invalid currency id '" + text + "'");
        }
        return id;
    }

    private static long currencyAmount(ContentFields fields) throws ContentException {
        String field = fields.has(CurrencyIds.ANTCOINS_SHORTHAND) ? CurrencyIds.ANTCOINS_SHORTHAND : "amount";
        long amount = JsonFields.asLong(fields.require(field), fields.at(field));
        if (amount < 1 || amount > TradeLimits.MAX_CURRENCY_AMOUNT) {
            throw fields.at(field).fail("Amount must be within 1.." + TradeLimits.MAX_CURRENCY_AMOUNT + " but is " + amount);
        }
        return amount;
    }

    private static StockLimit stock(ContentFields fields) throws ContentException {
        if (!fields.has("stock")) {
            return StockLimit.UNLIMITED;
        }
        JsonElement element = fields.get("stock");
        ParseContext ctx = fields.at("stock");
        if (JsonFields.isNumber(element)) {
            return StockLimit.perPlayer(JsonFields.asInt(element, 1, TradeLimits.MAX_STOCK, ctx));
        }
        if (JsonFields.isString(element) && element.getAsString().equals("unlimited")) {
            return StockLimit.UNLIMITED;
        }
        ContentFields stock = ContentFields.of(element, ctx, "limit", "scope");
        int limit = JsonFields.asInt(stock.require("limit"), 1, TradeLimits.MAX_STOCK, stock.at("limit"));
        String scopeName = stock.optString("scope", StockLimit.Scope.PER_PLAYER.serializedName());
        StockLimit.Scope scope = StockLimit.Scope.byName(scopeName)
                .orElseThrow(() -> stock.at("scope").fail("Unknown stock scope '" + scopeName + "' (per_player or global)"));
        stock.finish();
        return new StockLimit(scope, limit);
    }

    private static Restock restock(ContentFields fields) throws ContentException {
        if (!fields.has("restock")) {
            return Restock.NEVER;
        }
        JsonElement element = fields.get("restock");
        ParseContext ctx = fields.at("restock");
        if (JsonFields.isNumber(element)) {
            long ticks = JsonFields.asLong(element, ctx);
            if (ticks < 1) {
                throw ctx.fail("A restock interval must be at least 1 tick");
            }
            return Restock.everyTicks(ticks);
        }
        if (JsonFields.isString(element)) {
            String name = element.getAsString();
            Restock.Kind kind = Restock.Kind.byName(name)
                    .filter(k -> k != Restock.Kind.TICKS)
                    .orElseThrow(() -> ctx.fail("Unknown restock '" + name + "' (never, daily, weekly or a tick count)"));
            return kind == Restock.Kind.DAILY ? Restock.DAILY : kind == Restock.Kind.WEEKLY ? Restock.WEEKLY : Restock.NEVER;
        }
        throw ctx.fail("Expected never, daily, weekly or a tick count");
    }

    private List<PriceModifier> modifiers(ContentFields fields) throws ContentException {
        List<PriceModifier> modifiers = new ArrayList<>();
        JsonArray array = fields.optArray("price_modifiers");
        if (array == null) {
            return modifiers;
        }
        ParseContext ctx = fields.at("price_modifiers");
        if (array.size() > TradeLimits.MAX_MODIFIERS) {
            throw ctx.fail("An offer can have at most " + TradeLimits.MAX_MODIFIERS + " price modifiers");
        }
        for (int i = 0; i < array.size(); i++) {
            ContentFields modifier = ContentFields.of(array.get(i), ctx.at(i), "if", "multiplier", "add");
            boolean multiply = modifier.has("multiplier");
            if (multiply == modifier.has("add")) {
                throw ctx.at(i).fail("Give exactly one of \"multiplier\" or \"add\"");
            }
            Condition condition = modifier.condition("if", logic);
            if (multiply) {
                double value = modifier.optDouble("multiplier", 1);
                if (value <= 0 || !Double.isFinite(value)) {
                    throw modifier.at("multiplier").fail("A multiplier must be greater than 0");
                }
                modifiers.add(PriceModifier.multiply(condition, value));
            } else {
                double value = modifier.optDouble("add", 0);
                if (!Double.isFinite(value)) {
                    throw modifier.at("add").fail("Expected a finite number");
                }
                modifiers.add(PriceModifier.add(condition, value));
            }
            modifier.finish();
        }
        return modifiers;
    }

    private static TierPrices tierPrices(ContentFields fields) throws ContentException {
        if (!fields.has("affinity_prices") && !fields.has("affinity_npc") && !fields.has("reputation_prices")) {
            return TierPrices.NONE;
        }
        Map<String, Double> affinity = fields.has("affinity_prices") ? tierMap(fields.get("affinity_prices"), fields.at("affinity_prices")) : null;
        TbId npc = fields.has("affinity_npc")
                ? JsonFields.parseId(fields.requireString("affinity_npc"), fields.ctx().defaultNamespace(), fields.at("affinity_npc"))
                : null;
        TbId faction = null;
        Map<String, Double> reputation = null;
        if (fields.has("reputation_prices")) {
            ContentFields prices = ContentFields.of(fields.get("reputation_prices"), fields.at("reputation_prices"), "faction", "tiers");
            faction = JsonFields.parseId(prices.requireString("faction"), fields.ctx().defaultNamespace(), prices.at("faction"));
            reputation = tierMap(prices.require("tiers"), prices.at("tiers"));
            prices.finish();
        }
        return new TierPrices(affinity, npc, faction, reputation);
    }

    private static Map<String, Double> tierMap(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        if (obj.size() > MAX_TIER_PRICES) {
            throw ctx.fail("At most " + MAX_TIER_PRICES + " tier prices are allowed");
        }
        Map<String, Double> map = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            double value = JsonFields.asNumber(entry.getValue(), ctx.at(entry.getKey()));
            if (!(value > 0) || !Double.isFinite(value)) {
                throw ctx.at(entry.getKey()).fail("A tier price multiplier must be greater than 0");
            }
            map.put(entry.getKey(), value);
        }
        return map;
    }

    private static ItemMatcher matcher(String text, ParseContext ctx) throws ContentException {
        String trimmed = text.trim();
        boolean tag = trimmed.startsWith("#");
        return new ItemMatcher(itemId(tag ? trimmed.substring(1) : trimmed, ctx), tag, null);
    }

    private static String components(ContentFields fields) throws ContentException {
        if (!fields.has("components")) {
            return null;
        }
        JsonElement value = fields.get("components");
        if (JsonFields.isString(value)) {
            return value.getAsString();
        }
        if (value.isJsonObject()) {
            return value.toString();
        }
        throw fields.at("components").fail("\"components\" must be an object or a string");
    }

    private static TbId itemId(String text, ParseContext ctx) throws ContentException {
        TbId id = TbId.tryParse(text.trim(), MINECRAFT);
        if (id == null) {
            throw ctx.fail("Invalid item id '" + text + "'");
        }
        return id;
    }
}
