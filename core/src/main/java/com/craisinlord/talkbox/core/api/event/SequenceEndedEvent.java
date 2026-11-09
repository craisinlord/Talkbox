package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.UUID;

public interface SequenceEndedEvent {
    UUID player();

    UUID run();

    TbId sequence();

    SequenceEndKind kind();
}
