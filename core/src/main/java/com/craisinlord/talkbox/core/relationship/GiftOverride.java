package com.craisinlord.talkbox.core.relationship;

import java.util.EnumMap;
import java.util.Map;

public record GiftOverride(Integer perDay, Integer perWeek, Map<GiftCategory, Double> values) {
    public static final GiftOverride NONE = new GiftOverride(null, null, Map.of());

    public GiftOverride {
        EnumMap<GiftCategory, Double> copy = new EnumMap<>(GiftCategory.class);
        if (values != null) {
            copy.putAll(values);
        }
        values = Map.copyOf(copy);
    }

    public GiftRules apply(GiftRules base) {
        GiftRules rules = base == null ? GiftRules.DEFAULT : base;
        return new GiftRules(perDay == null ? rules.perDay() : perDay, perWeek == null ? rules.perWeek() : perWeek, rules.values())
                .withValues(values);
    }

    public boolean isEmpty() {
        return perDay == null && perWeek == null && values.isEmpty();
    }
}
