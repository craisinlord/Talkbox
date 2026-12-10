package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import java.util.UUID;

public interface NpcAttackEvent {
    TbId event();

    TbId npc();

    UUID attacker();

    UUID target();

    TbId targetType();

    String role();

    String side();

    Optional<UUID> leader();

    Optional<TbId> battle();

    boolean handled();

    void handle();
}
