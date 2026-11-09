package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record ConversationInfo(UUID player, UUID session, TbId npc, TbId dialogue) {
    public ConversationInfo {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(session, "session");
    }

    public ConversationInfo withDialogue(TbId current) {
        return current == null || current.equals(dialogue) ? this : new ConversationInfo(player, session, npc, current);
    }

    public Optional<TbId> npcId() {
        return Optional.ofNullable(npc);
    }

    public Optional<TbId> dialogueId() {
        return Optional.ofNullable(dialogue);
    }
}
