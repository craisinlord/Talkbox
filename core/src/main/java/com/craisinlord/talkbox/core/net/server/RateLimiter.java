package com.craisinlord.talkbox.core.net.server;

import com.craisinlord.talkbox.core.net.message.MessageCategory;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

public final class RateLimiter {
    private final RateLimitConfig config;
    private final LongSupplier clockMillis;
    private final Map<UUID, Buckets> players = new ConcurrentHashMap<>();

    public RateLimiter(RateLimitConfig config, LongSupplier clockMillis) {
        this.config = Objects.requireNonNull(config, "config");
        this.clockMillis = Objects.requireNonNull(clockMillis, "clockMillis");
    }

    public boolean tryAcquire(UUID player, MessageCategory category) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(category, "category");
        Buckets buckets = players.computeIfAbsent(player, ignored -> new Buckets());
        return buckets.tryAcquire(category, config.limit(category), clockMillis.getAsLong());
    }

    public void forget(UUID player) {
        players.remove(player);
    }

    public int trackedPlayers() {
        return players.size();
    }

    private static final class Buckets {
        private final double[] tokens = new double[MessageCategory.values().length];
        private final long[] updated = new long[MessageCategory.values().length];
        private final boolean[] initialized = new boolean[MessageCategory.values().length];

        private synchronized boolean tryAcquire(MessageCategory category, RateLimit limit, long now) {
            int slot = category.ordinal();
            if (!initialized[slot]) {
                initialized[slot] = true;
                tokens[slot] = limit.burst();
                updated[slot] = now;
            }
            long elapsed = Math.max(0L, now - updated[slot]);
            tokens[slot] = Math.min(limit.burst(), tokens[slot] + elapsed * limit.refillPerSecond() / 1000.0);
            updated[slot] = Math.max(updated[slot], now);
            if (tokens[slot] >= 1.0) {
                tokens[slot] -= 1.0;
                return true;
            }
            return false;
        }
    }
}
