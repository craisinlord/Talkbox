package com.craisinlord.talkbox.core.api.event;

import java.util.UUID;

public interface ChoiceMadeEvent {
    ConversationInfo conversation();

    String choice();

    default UUID player() {
        return conversation().player();
    }
}
