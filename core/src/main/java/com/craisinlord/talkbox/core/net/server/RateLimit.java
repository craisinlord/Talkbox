package com.craisinlord.talkbox.core.net.server;

public record RateLimit(int burst, double refillPerSecond) {
    public RateLimit {
        if (burst < 1) {
            throw new IllegalArgumentException("burst must be at least 1");
        }
        if (!(refillPerSecond > 0.0) || !Double.isFinite(refillPerSecond)) {
            throw new IllegalArgumentException("refillPerSecond must be positive and finite");
        }
    }
}
