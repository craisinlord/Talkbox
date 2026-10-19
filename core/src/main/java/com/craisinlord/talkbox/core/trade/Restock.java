package com.craisinlord.talkbox.core.trade;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public record Restock(Kind kind, long ticks) {
    public static final Restock NEVER = new Restock(Kind.NEVER, 0);
    public static final Restock DAILY = new Restock(Kind.DAILY, 0);
    public static final Restock WEEKLY = new Restock(Kind.WEEKLY, 0);

    public enum Kind {
        NEVER,
        DAILY,
        WEEKLY,
        TICKS;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Kind> byName(String name) {
            for (Kind kind : values()) {
                if (kind.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                    return Optional.of(kind);
                }
            }
            return Optional.empty();
        }
    }

    public Restock {
        Objects.requireNonNull(kind, "kind");
        if (kind == Kind.TICKS ? ticks < 1 : ticks != 0) {
            throw new IllegalArgumentException(kind == Kind.TICKS ? "ticks must be >= 1" : "ticks only apply to tick restocks");
        }
    }

    public static Restock everyTicks(long ticks) {
        return new Restock(Kind.TICKS, ticks);
    }

    public boolean isRestocked(long since, long now) {
        switch (kind) {
            case DAILY:
                return Math.floorDiv(now, TradeLimits.TICKS_PER_DAY) != Math.floorDiv(since, TradeLimits.TICKS_PER_DAY);
            case WEEKLY:
                return Math.floorDiv(now, TradeLimits.TICKS_PER_WEEK) != Math.floorDiv(since, TradeLimits.TICKS_PER_WEEK);
            case TICKS:
                return now - since >= ticks || now < since;
            default:
                return false;
        }
    }

    public long nextRestock(long since) {
        switch (kind) {
            case DAILY:
                return Math.floorDiv(since, TradeLimits.TICKS_PER_DAY) * TradeLimits.TICKS_PER_DAY + TradeLimits.TICKS_PER_DAY;
            case WEEKLY:
                return Math.floorDiv(since, TradeLimits.TICKS_PER_WEEK) * TradeLimits.TICKS_PER_WEEK + TradeLimits.TICKS_PER_WEEK;
            case TICKS:
                return since + ticks;
            default:
                return -1;
        }
    }
}
