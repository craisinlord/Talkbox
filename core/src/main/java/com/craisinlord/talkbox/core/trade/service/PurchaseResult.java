package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.trade.TradeCost;
import java.util.List;
import java.util.Objects;

public record PurchaseResult(PurchaseStatus status, String offerKey, int times, List<TradeCost> paid, List<String> issues) {
    public PurchaseResult {
        Objects.requireNonNull(status, "status");
        offerKey = offerKey == null ? "" : offerKey;
        paid = List.copyOf(paid);
        issues = List.copyOf(issues);
    }

    public static PurchaseResult failure(PurchaseStatus status, String offerKey, int times) {
        return new PurchaseResult(status, offerKey, times, List.of(), List.of());
    }

    public static PurchaseResult failure(PurchaseStatus status, String offerKey, int times, List<String> issues) {
        return new PurchaseResult(status, offerKey, times, List.of(), issues);
    }

    public boolean success() {
        return status.success();
    }
}
