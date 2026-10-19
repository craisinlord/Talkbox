package com.craisinlord.talkbox.core.trade;

public final class TradeLimits {
    public static final int CURRENT_FORMAT = 1;
    public static final int MAX_OFFERS = 64;
    public static final int MIN_COSTS = 1;
    public static final int MAX_COSTS = 3;
    public static final int MAX_RESULTS = 8;
    public static final int MAX_COST_COUNT = 4_096;
    public static final int MAX_EFFECTIVE_ITEM_COUNT = 1_000_000;
    public static final long MAX_CURRENCY_AMOUNT = 1_000_000_000_000L;
    public static final int MAX_STOCK = 1_000_000;
    public static final int MAX_TIMES = 64;
    public static final int MAX_MODIFIERS = 16;
    public static final long TICKS_PER_DAY = 24_000L;
    public static final long TICKS_PER_WEEK = TICKS_PER_DAY * 7L;

    private TradeLimits() {}
}
