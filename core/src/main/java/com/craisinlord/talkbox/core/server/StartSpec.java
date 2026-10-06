package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.Participant;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

record StartSpec(UUID player, NpcHandle handle, NpcDefinition npc, List<Participant> extraParticipants, TbId dialogue, String node,
        TriggerKind trigger, int priority) {
    StartSpec {
        Objects.requireNonNull(player, "player");
        extraParticipants = extraParticipants == null ? List.of() : List.copyOf(extraParticipants);
        trigger = trigger == null ? TriggerKind.API : trigger;
    }

    static int defaultPriority(TriggerKind trigger) {
        return trigger == TriggerKind.COMMAND ? SessionLink.PRIORITY_COMMAND : SessionLink.PRIORITY_INTERACT;
    }
}
