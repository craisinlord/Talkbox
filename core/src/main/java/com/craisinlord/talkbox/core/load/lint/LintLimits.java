package com.craisinlord.talkbox.core.load.lint;

public record LintLimits(int maxNodesPerDialogue, int maxLinesPerNode, int maxChoicesPerNode) {
    public static final LintLimits DEFAULT = new LintLimits(512, 256, 12);

    public LintLimits {
        if (maxNodesPerDialogue < 1 || maxLinesPerNode < 1 || maxChoicesPerNode < 1) {
            throw new IllegalArgumentException("Limits must be at least 1");
        }
    }
}
