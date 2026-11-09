package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import java.util.UUID;

public interface LineShownEvent {
    ConversationInfo conversation();

    String line();

    Optional<TbId> speaker();

    default UUID player() {
        return conversation().player();
    }
}
