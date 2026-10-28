package com.craisinlord.talkbox.core.quest.def;

import java.util.Locale;
import java.util.Optional;

public enum StageOrder {
    ANY_ORDER,
    SEQUENTIAL;

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<StageOrder> byName(String name) {
        for (StageOrder order : values()) {
            if (order.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                return Optional.of(order);
            }
        }
        return Optional.empty();
    }
}
