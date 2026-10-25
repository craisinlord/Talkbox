package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.trigger.IdMatcher;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GiftTable {
    public static final GiftTable EMPTY = new GiftTable(Map.of());

    private final Map<GiftCategory, List<IdMatcher>> matchers;

    public GiftTable(Map<GiftCategory, List<IdMatcher>> matchers) {
        EnumMap<GiftCategory, List<IdMatcher>> copy = new EnumMap<>(GiftCategory.class);
        if (matchers != null) {
            matchers.forEach((category, list) -> {
                if (category != GiftCategory.NEUTRAL && list != null && !list.isEmpty()) {
                    copy.put(category, List.copyOf(list));
                }
            });
        }
        this.matchers = Map.copyOf(copy);
    }

    public Map<GiftCategory, List<IdMatcher>> matchers() {
        return matchers;
    }

    public List<IdMatcher> of(GiftCategory category) {
        return matchers.getOrDefault(category, List.of());
    }

    public boolean isEmpty() {
        return matchers.isEmpty();
    }

    public GiftCategory categorize(TbId item, Set<TbId> tags) {
        if (item == null) {
            return GiftCategory.NEUTRAL;
        }
        GiftCategory best = GiftCategory.NEUTRAL;
        int bestSpecificity = 0;
        for (GiftCategory category : GiftCategory.PRECEDENCE) {
            for (IdMatcher matcher : of(category)) {
                if (matcher.specificity() > bestSpecificity && matcher.matches(item, tags)) {
                    best = category;
                    bestSpecificity = matcher.specificity();
                }
            }
        }
        return best;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof GiftTable table && table.matchers.equals(matchers);
    }

    @Override
    public int hashCode() {
        return matchers.hashCode();
    }
}
