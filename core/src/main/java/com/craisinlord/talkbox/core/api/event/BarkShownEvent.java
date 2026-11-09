package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.UUID;

public interface BarkShownEvent {
    UUID player();

    TbId npc();

    TbId set();

    String bark();

    List<UUID> viewers();
}
