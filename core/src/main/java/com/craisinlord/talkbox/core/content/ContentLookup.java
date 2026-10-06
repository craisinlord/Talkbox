package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collection;
import java.util.Optional;

public interface ContentLookup {
    Optional<DialogueDefinition> dialogue(TbId id);

    Optional<NpcDefinition> npc(TbId id);

    Collection<DialogueDefinition> dialogues();

    Collection<NpcDefinition> npcs();
}
