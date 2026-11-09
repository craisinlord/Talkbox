package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import java.util.Optional;
import java.util.UUID;

public interface VariableChangedEvent {
    Optional<UUID> player();

    Optional<TbId> npc();

    String variable();

    Optional<Value> before();

    Optional<Value> now();
}
