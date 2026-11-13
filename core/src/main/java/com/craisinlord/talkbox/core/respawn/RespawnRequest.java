package com.craisinlord.talkbox.core.respawn;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public record RespawnRequest(TbId npc, String entity, String snapshot, Vec3 pos, TbId dimension, int life) {
    public RespawnRequest {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(pos, "pos");
    }
}
