package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;

@FunctionalInterface
public interface SessionListener {
    SessionListener NONE = (session, effect) -> {};

    void onEffect(ConversationSession session, ConversationEffect effect);

    default void onStarted(ConversationSession session) {}
}
