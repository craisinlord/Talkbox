package com.craisinlord.talkbox.core.trade.stock;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Optional;

public final class TradeStockCodec {
    public static final int SCHEMA = 1;
    public static final String SECTION = "trade_stock";

    private TradeStockCodec() {}

    public static JsonObject encode(TradeStock stock) {
        JsonObject json = new JsonObject();
        json.addProperty("schema", SCHEMA);
        JsonObject trades = new JsonObject();
        for (Map.Entry<TbId, Map<String, StockEntry>> trade : stock.entries().entrySet()) {
            JsonObject offers = new JsonObject();
            for (Map.Entry<String, StockEntry> offer : trade.getValue().entrySet()) {
                JsonObject entry = new JsonObject();
                entry.addProperty("used", offer.getValue().used());
                entry.addProperty("since", offer.getValue().since());
                offers.add(offer.getKey(), entry);
            }
            trades.add(trade.getKey().toString(), offers);
        }
        json.add("trades", trades);
        return json;
    }

    public static TradeStock decode(JsonObject json) {
        TradeStock stock = new TradeStock();
        if (json == null) {
            return stock;
        }
        int schema = json.has("schema") ? json.get("schema").getAsInt() : SCHEMA;
        if (schema > SCHEMA) {
            throw new IllegalArgumentException("Trade stock schema " + schema + " is newer than supported (" + SCHEMA + ")");
        }
        if (!json.has("trades") || !json.get("trades").isJsonObject()) {
            return stock;
        }
        for (Map.Entry<String, JsonElement> trade : json.getAsJsonObject("trades").entrySet()) {
            TbId id = TbId.tryParse(trade.getKey(), TbId.DEFAULT_NAMESPACE);
            if (id == null || !trade.getValue().isJsonObject()) {
                continue;
            }
            for (Map.Entry<String, JsonElement> offer : trade.getValue().getAsJsonObject().entrySet()) {
                decodeEntry(offer.getValue()).ifPresent(entry -> stock.put(id, offer.getKey(), entry));
            }
        }
        return stock;
    }

    private static Optional<StockEntry> decodeEntry(JsonElement element) {
        try {
            JsonObject obj = element.getAsJsonObject();
            int used = obj.get("used").getAsInt();
            long since = obj.has("since") ? obj.get("since").getAsLong() : 0L;
            return used < 0 ? Optional.empty() : Optional.of(new StockEntry(used, since));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
