package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.UUID;

public interface TriggerFiredEvent {
    UUID player();

    TbId set();

    String trigger();
}
