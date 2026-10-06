package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.net.server.RateLimitConfig;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.concurrent.ExecutorService;
import java.util.function.LongSupplier;

public record ServerOptions(
        String modVersion,
        ExecutorService ioExecutor,
        LongSupplier clockMillis,
        LongSupplier seeds,
        RateLimitConfig rateLimits) {
    public static final String UNKNOWN_VERSION = "unknown";

    public ServerOptions {
        modVersion = modVersion == null || modVersion.isEmpty() ? UNKNOWN_VERSION : modVersion;
        clockMillis = clockMillis == null ? () -> System.nanoTime() / 1_000_000L : clockMillis;
        seeds = seeds == null ? randomSeeds() : seeds;
        rateLimits = rateLimits == null ? RateLimitConfig.defaults() : rateLimits;
    }

    public static ServerOptions defaults(String modVersion) {
        return new ServerOptions(modVersion, null, null, null, null);
    }

    public ServerOptions withIoExecutor(ExecutorService executor) {
        return new ServerOptions(modVersion, Objects.requireNonNull(executor, "executor"), clockMillis, seeds, rateLimits);
    }

    public ServerOptions withClock(LongSupplier clock) {
        return new ServerOptions(modVersion, ioExecutor, Objects.requireNonNull(clock, "clock"), seeds, rateLimits);
    }

    public ServerOptions withSeeds(LongSupplier seedSource) {
        return new ServerOptions(modVersion, ioExecutor, clockMillis, Objects.requireNonNull(seedSource, "seedSource"), rateLimits);
    }

    private static LongSupplier randomSeeds() {
        SplittableRandom random = new SplittableRandom(System.nanoTime() ^ System.currentTimeMillis());
        return () -> {
            synchronized (random) {
                return random.nextLong();
            }
        };
    }
}
