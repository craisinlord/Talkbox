package com.craisinlord.talkbox.core.net.server;

import com.craisinlord.talkbox.core.net.message.MessageCategory;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class RateLimitConfig {
    private final Map<MessageCategory, RateLimit> limits;

    private RateLimitConfig(Map<MessageCategory, RateLimit> limits) {
        this.limits = Collections.unmodifiableMap(new EnumMap<>(limits));
    }

    public static RateLimitConfig defaults() {
        Map<MessageCategory, RateLimit> limits = new EnumMap<>(MessageCategory.class);
        limits.put(MessageCategory.HANDSHAKE, new RateLimit(4, 0.2));
        limits.put(MessageCategory.DIALOGUE, new RateLimit(20, 10.0));
        limits.put(MessageCategory.INPUT, new RateLimit(5, 1.0));
        limits.put(MessageCategory.QUEST, new RateLimit(10, 2.0));
        limits.put(MessageCategory.TRADE, new RateLimit(10, 5.0));
        limits.put(MessageCategory.SEQUENCE, new RateLimit(20, 10.0));
        limits.put(MessageCategory.EDITOR, new RateLimit(20, 5.0));
        limits.put(MessageCategory.FRAME, new RateLimit(200, 100.0));
        return new RateLimitConfig(limits);
    }

    public RateLimit limit(MessageCategory category) {
        return limits.get(Objects.requireNonNull(category, "category"));
    }

    public RateLimitConfig with(MessageCategory category, RateLimit limit) {
        Map<MessageCategory, RateLimit> copy = new EnumMap<>(limits);
        copy.put(Objects.requireNonNull(category, "category"), Objects.requireNonNull(limit, "limit"));
        return new RateLimitConfig(copy);
    }

    public Map<MessageCategory, RateLimit> asMap() {
        return limits;
    }
}
