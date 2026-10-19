package com.craisinlord.talkbox.core.trade.stock;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.trade.Restock;
import com.craisinlord.talkbox.core.trade.StockLimit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class TradeStock {
    private final Map<TbId, Map<String, StockEntry>> entries = new LinkedHashMap<>();

    public Optional<StockEntry> entry(TbId trade, String offer) {
        Map<String, StockEntry> byOffer = entries.get(trade);
        return byOffer == null ? Optional.empty() : Optional.ofNullable(byOffer.get(offer));
    }

    public int used(TbId trade, String offer, Restock restock, long now) {
        Optional<StockEntry> entry = entry(trade, offer);
        if (entry.isEmpty() || restock.isRestocked(entry.get().since(), now)) {
            return 0;
        }
        return entry.get().used();
    }

    public int remaining(TbId trade, String offer, StockLimit limit, Restock restock, long now) {
        if (limit.unlimited()) {
            return -1;
        }
        return Math.max(0, limit.limit() - used(trade, offer, restock, now));
    }

    public void record(TbId trade, String offer, int times, Restock restock, long now) {
        Objects.requireNonNull(trade, "trade");
        Objects.requireNonNull(offer, "offer");
        if (times < 1) {
            throw new IllegalArgumentException("times must be >= 1");
        }
        Optional<StockEntry> current = entry(trade, offer);
        StockEntry next = current.isEmpty() || restock.isRestocked(current.get().since(), now)
                ? new StockEntry(times, now)
                : new StockEntry(saturatedAdd(current.get().used(), times), current.get().since());
        put(trade, offer, next);
    }

    public void put(TbId trade, String offer, StockEntry entry) {
        entries.computeIfAbsent(trade, k -> new LinkedHashMap<>()).put(offer, entry);
    }

    public boolean resetOffer(TbId trade, String offer) {
        Map<String, StockEntry> byOffer = entries.get(trade);
        if (byOffer == null || byOffer.remove(offer) == null) {
            return false;
        }
        if (byOffer.isEmpty()) {
            entries.remove(trade);
        }
        return true;
    }

    public Map<TbId, Map<String, StockEntry>> entries() {
        Map<TbId, Map<String, StockEntry>> copy = new LinkedHashMap<>();
        entries.forEach((trade, byOffer) -> copy.put(trade, Collections.unmodifiableMap(new LinkedHashMap<>(byOffer))));
        return Collections.unmodifiableMap(copy);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    private static int saturatedAdd(int a, int b) {
        long sum = (long) a + b;
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }
}
