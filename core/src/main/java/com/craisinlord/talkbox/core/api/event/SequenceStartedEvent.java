package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.UUID;

public interface SequenceStartedEvent {
    UUID player();

    UUID run();

    TbId sequence();
}
