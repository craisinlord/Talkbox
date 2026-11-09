package com.craisinlord.talkbox.core.api.event;

import java.util.UUID;

public interface ConversationEndedEvent {
    ConversationInfo conversation();

    String reason();

    default UUID player() {
        return conversation().player();
    }
}
