package com.craisinlord.talkbox.core.state.store;

public record StateLimits(int maxSeenRefs, int maxTakenChoices, int maxNodeVisits) {
    public static final StateLimits DEFAULT = new StateLimits(4096, 65_536, 65_536);

    public StateLimits {
        requirePositive(maxSeenRefs, "maxSeenRefs");
        requirePositive(maxTakenChoices, "maxTakenChoices");
        requirePositive(maxNodeVisits, "maxNodeVisits");
    }

    private static void requirePositive(int value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1 but was " + value);
        }
    }
}
