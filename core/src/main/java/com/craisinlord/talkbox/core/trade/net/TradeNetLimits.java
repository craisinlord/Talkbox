package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.WireDecoder;
import com.craisinlord.talkbox.core.trade.TradeLimits;
import com.craisinlord.talkbox.core.trade.TradeParser;

public final class TradeNetLimits {
    public static final int MAX_OFFERS = TradeLimits.MAX_OFFERS;
    public static final int MAX_COSTS = TradeLimits.MAX_COSTS;
    public static final int MAX_RESULTS = TradeLimits.MAX_RESULTS;
    public static final int MAX_OFFER_KEY_CHARS = TradeParser.MAX_KEY_CHARS;
    public static final int MAX_TITLE_CHARS = 256;
    public static final int MAX_DESCRIPTION_CHARS = 1_024;
    public static final int MAX_HINT_CHARS = 256;
    public static final int MAX_LABEL_CHARS = 128;
    public static final int MAX_TRANSLATE_KEY_CHARS = 256;
    public static final int MAX_COMPONENTS_CHARS = 8_192;
    public static final int MAX_REASON_CHARS = 64;
    public static final int MAX_MESSAGE_CHARS = 512;
    public static final int MAX_STOCK = TradeLimits.MAX_STOCK;
    public static final int MAX_TIMES = TradeLimits.MAX_TIMES;
    public static final long MAX_AMOUNT = TradeLimits.MAX_CURRENCY_AMOUNT * TradeLimits.MAX_TIMES;
    public static final int MAX_CATALOG_TABLES = 4_096;
    public static final int MAX_NPC_NAME_CHARS = 128;
    public static final int MAX_CATALOG_MESSAGE_BYTES = 786_432;

    private TradeNetLimits() {}

    static <T> T decode(WireDecoder<T> decoder, ByteReader in) throws MalformedMessageException {
        try {
            return decoder.decode(in);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new MalformedMessageException("Invalid trade payload: " + e.getMessage(), e);
        }
    }

    static int range(int value, int min, int max, String name) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " " + value + " outside " + min + ".." + max);
        }
        return value;
    }

    static long range(long value, long min, long max, String name) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " " + value + " outside " + min + ".." + max);
        }
        return value;
    }

    static String clip(String text, int maxChars) {
        if (text == null) {
            return null;
        }
        if (text.length() <= maxChars) {
            return text;
        }
        int end = maxChars;
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end);
    }
}
