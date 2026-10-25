package com.craisinlord.talkbox.core.relationship;

import java.util.EnumMap;
import java.util.Map;

public record GiftRules(int perDay, int perWeek, Map<GiftCategory, Double> values) {
    public static final GiftRules DEFAULT = new GiftRules(1, 0, Map.of(
            GiftCategory.LOVED, 8.0,
            GiftCategory.LIKED, 4.0,
            GiftCategory.NEUTRAL, 1.0,
            GiftCategory.DISLIKED, -4.0,
            GiftCategory.HATED, -8.0));

    public GiftRules {
        perDay = Math.max(0, perDay);
        perWeek = Math.max(0, perWeek);
        EnumMap<GiftCategory, Double> copy = new EnumMap<>(GiftCategory.class);
        if (values != null) {
            copy.putAll(values);
        }
        copy.remove(GiftCategory.REFUSED);
        values = Map.copyOf(copy);
    }

    public double value(GiftCategory category) {
        Double value = values.get(category);
        return value == null ? 0 : value;
    }

    public GiftRules withValues(Map<GiftCategory, Double> overrides) {
        EnumMap<GiftCategory, Double> merged = new EnumMap<>(GiftCategory.class);
        merged.putAll(values);
        if (overrides != null) {
            merged.putAll(overrides);
        }
        return new GiftRules(perDay, perWeek, merged);
    }
}
