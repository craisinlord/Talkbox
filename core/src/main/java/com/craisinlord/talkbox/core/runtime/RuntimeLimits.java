package com.craisinlord.talkbox.core.runtime;

public record RuntimeLimits(int stepsPerTick, int maxNodesWithoutInteraction, int maxCallDepth) {
    public static final RuntimeLimits DEFAULT = new RuntimeLimits(256, 100, 16);

    public RuntimeLimits {
        if (stepsPerTick < 1) {
            throw new IllegalArgumentException("stepsPerTick must be >= 1");
        }
        if (maxNodesWithoutInteraction < 1) {
            throw new IllegalArgumentException("maxNodesWithoutInteraction must be >= 1");
        }
        if (maxCallDepth < 1) {
            throw new IllegalArgumentException("maxCallDepth must be >= 1");
        }
    }
}
