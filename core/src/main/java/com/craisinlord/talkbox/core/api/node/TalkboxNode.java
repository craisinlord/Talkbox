package com.craisinlord.talkbox.core.api.node;

@FunctionalInterface
public interface TalkboxNode {
    NodeResult enter(NodeContext context);

    default void cancelled(NodeContext context) {}
}
