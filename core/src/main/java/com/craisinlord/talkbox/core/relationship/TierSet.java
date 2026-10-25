package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.content.TextSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class TierSet {
    public static final TierSet EMPTY = new TierSet(List.of());
    public static final TierSet DEFAULT = new TierSet(List.of(
            builtIn("hostile", "Hostile", -100),
            builtIn("unfriendly", "Unfriendly", -40),
            builtIn("stranger", "Stranger", -10),
            builtIn("acquaintance", "Acquaintance", 10),
            builtIn("friend", "Friend", 30),
            builtIn("close_friend", "Close Friend", 60),
            builtIn("confidant", "Confidant", 90)));

    private final List<Tier> tiers;

    public TierSet(List<Tier> tiers) {
        List<Tier> sorted = new ArrayList<>(tiers);
        sorted.sort(Comparator.comparingDouble(Tier::from));
        Set<String> ids = new LinkedHashSet<>();
        for (Tier tier : sorted) {
            if (!ids.add(tier.id())) {
                throw new IllegalArgumentException("Duplicate tier id '" + tier.id() + "'");
            }
        }
        this.tiers = Collections.unmodifiableList(sorted);
    }

    public List<Tier> tiers() {
        return tiers;
    }

    public int size() {
        return tiers.size();
    }

    public boolean isEmpty() {
        return tiers.isEmpty();
    }

    public Tier get(int index) {
        return tiers.get(index);
    }

    public Optional<Tier> tierFor(double value) {
        if (tiers.isEmpty()) {
            return Optional.empty();
        }
        Tier found = tiers.get(0);
        for (Tier tier : tiers) {
            if (value >= tier.from()) {
                found = tier;
            } else {
                break;
            }
        }
        return Optional.of(found);
    }

    public int indexFor(double value) {
        return tierFor(value).map(tiers::indexOf).orElse(-1);
    }

    public int rank(String id) {
        for (int i = 0; i < tiers.size(); i++) {
            if (tiers.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    public Optional<Tier> find(String id) {
        int rank = rank(id);
        return rank < 0 ? Optional.empty() : Optional.of(tiers.get(rank));
    }

    public Optional<Tier> next(Tier tier) {
        int rank = tier == null ? -1 : rank(tier.id());
        return rank < 0 || rank + 1 >= tiers.size() ? Optional.empty() : Optional.of(tiers.get(rank + 1));
    }

    public Set<String> ids() {
        Set<String> ids = new LinkedHashSet<>();
        tiers.forEach(tier -> ids.add(tier.id()));
        return ids;
    }

    public boolean contains(String id) {
        return rank(id) >= 0;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TierSet set && set.tiers.equals(tiers);
    }

    @Override
    public int hashCode() {
        return tiers.hashCode();
    }

    @Override
    public String toString() {
        return "TierSet" + ids();
    }

    private static Tier builtIn(String id, String name, double from) {
        return new Tier(id, TextSource.translated("talkbox.tier." + id, name), from);
    }
}
