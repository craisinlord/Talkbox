package com.craisinlord.talkbox.core.state;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.UUID;

@FunctionalInterface
public interface VariableSink {
    VariableSink NONE = (player, npc, ref, old, now) -> {};

    void changed(UUID player, TbId npc, VariableRef ref, Value old, Value now);
}
