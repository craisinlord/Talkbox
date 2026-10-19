package com.craisinlord.talkbox.core.trade;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public record StockLimit(Scope scope, int limit) {
    public static final StockLimit UNLIMITED = new StockLimit(Scope.PER_PLAYER, -1);

    public enum Scope {
        PER_PLAYER,
        GLOBAL;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Scope> byName(String name) {
            for (Scope scope : values()) {
                if (scope.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                    return Optional.of(scope);
                }
            }
            return Optional.empty();
        }
    }

    public StockLimit {
        Objects.requireNonNull(scope, "scope");
        if (limit < -1 || limit == 0) {
            throw new IllegalArgumentException("limit must be -1 (unlimited) or >= 1");
        }
    }

    public static StockLimit perPlayer(int limit) {
        return new StockLimit(Scope.PER_PLAYER, limit);
    }

    public static StockLimit global(int limit) {
        return new StockLimit(Scope.GLOBAL, limit);
    }

    public boolean unlimited() {
        return limit < 0;
    }
}
