package com.craisinlord.talkbox.core.platform;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record NpcHandle(Kind kind, TbId npc, String handle, int networkId) {
    public enum Kind { ENTITY, BLOCK, ITEM, VIRTUAL }

    public NpcHandle {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(handle, "handle");
    }

    public static NpcHandle entity(TbId npc, String entityUuid, int networkId) {
        return new NpcHandle(Kind.ENTITY, npc, entityUuid, networkId);
    }

    public static NpcHandle block(TbId npc, String dimensionAndPos) {
        return new NpcHandle(Kind.BLOCK, npc, dimensionAndPos, -1);
    }

    public static NpcHandle virtual(TbId npc) {
        return new NpcHandle(Kind.VIRTUAL, npc, "virtual", -1);
    }
}
