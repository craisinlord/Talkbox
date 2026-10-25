package com.craisinlord.talkbox.core.trigger.server;

public record ItemUseResult(boolean cancelVanilla, int consume) {
    public static final ItemUseResult PASS = new ItemUseResult(false, 0);

    public ItemUseResult {
        consume = cancelVanilla ? Math.max(0, consume) : 0;
    }
}
