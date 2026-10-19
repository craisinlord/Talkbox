package com.craisinlord.talkbox.core.trade.stock;

public record StockEntry(int used, long since) {
    public StockEntry {
        if (used < 0) {
            throw new IllegalArgumentException("used must be >= 0");
        }
    }
}
