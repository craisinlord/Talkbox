package com.craisinlord.talkbox.core.api.event;

import java.util.UUID;

public interface ConversationStartedEvent {
    ConversationInfo conversation();

    default UUID player() {
        return conversation().player();
    }
}
