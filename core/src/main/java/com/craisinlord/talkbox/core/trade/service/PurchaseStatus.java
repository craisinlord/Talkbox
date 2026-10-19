package com.craisinlord.talkbox.core.trade.service;

import java.util.Locale;
import java.util.Optional;

public enum PurchaseStatus {
    SUCCESS("Pleasure doing business."),
    UNKNOWN_OFFER("That offer is not available."),
    INVALID_QUANTITY("That quantity is not allowed."),
    LOCKED("You can't make this trade yet."),
    UNAVAILABLE("This trade is unavailable right now."),
    OUT_OF_STOCK("Out of stock."),
    CANNOT_AFFORD("You can't afford that."),
    PAYMENT_FAILED("The payment could not be completed."),
    NOT_OPEN("No trade is open.");

    private final String fallback;

    PurchaseStatus(String fallback) {
        this.fallback = fallback;
    }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "talkbox.trade.result." + serializedName();
    }

    public String fallbackMessage() {
        return fallback;
    }

    public boolean success() {
        return this == SUCCESS;
    }

    public static Optional<PurchaseStatus> byName(String name) {
        for (PurchaseStatus status : values()) {
            if (status.serializedName().equals(name)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }
}
