package com.craisinlord.talkbox.core.trade;

import java.util.Locale;
import java.util.Optional;

public enum OfferKind {
    BUY,
    SELL;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<OfferKind> byName(String name) {
        for (OfferKind kind : values()) {
            if (kind.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
