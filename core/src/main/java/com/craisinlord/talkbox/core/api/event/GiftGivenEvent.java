package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import java.util.UUID;

public interface GiftGivenEvent {
    UUID player();

    TbId npc();

    TbId item();

    Optional<String> category();
}
