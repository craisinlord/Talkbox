package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record ContextRequest(UUID session, UUID player, TbId npc, Participants participants) {
    public ContextRequest {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(player, "player");
        participants = participants == null ? Participants.empty() : participants;
    }

    public Optional<TbId> npcId() {
        return Optional.ofNullable(npc);
    }
}
