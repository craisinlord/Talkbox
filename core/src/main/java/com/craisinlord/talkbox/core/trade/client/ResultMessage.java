package com.craisinlord.talkbox.core.trade.client;

public record ResultMessage(String offerKey, boolean success, String reason, String fallback) {
    public static final String KEY_PREFIX = "talkbox.trade.result.";

    public ResultMessage {
        offerKey = offerKey == null ? "" : offerKey;
        reason = reason == null ? "" : reason;
        fallback = fallback == null ? "" : fallback;
    }

    public String translationKey() {
        return KEY_PREFIX + (reason.isEmpty() ? (success ? "success" : "unknown") : reason);
    }
}
