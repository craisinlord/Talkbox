package com.craisinlord.talkbox.core.api.event;

import java.util.UUID;

public interface NodeReachedEvent {
    ConversationInfo conversation();

    String node();

    default UUID player() {
        return conversation().player();
    }
}
