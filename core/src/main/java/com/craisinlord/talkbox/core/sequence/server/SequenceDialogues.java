package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface SequenceDialogues {
    SequenceDialogues NONE = new SequenceDialogues() {};

    default Optional<UUID> open(UUID player, UUID outerSession, TbId dialogue, String node, NpcHandle speaker, Map<String, NpcHandle> cast) {
        return Optional.empty();
    }

    default void close(UUID player, UUID session) {}
}
