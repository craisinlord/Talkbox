package com.craisinlord.talkbox.core.respawn;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public record NpcDeath(NpcHandle npc, Vec3 pos, TbId dimension, boolean deliberate, boolean fell, UUID killer, Supplier<String> snapshot) {
    public NpcDeath {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(snapshot, "snapshot");
    }
}
