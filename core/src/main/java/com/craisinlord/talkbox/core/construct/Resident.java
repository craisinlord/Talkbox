package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;

public record Resident(TbId npc, TbId entity, TbId profession, double x, double y, double z, float yaw) {
    public static final TbId NPC_ENTITY = TbId.talkbox("npc");
    public static final TbId VILLAGER = TbId.of("minecraft", "villager");

    public Resident {
        entity = entity != null ? entity : profession != null || npc == null ? VILLAGER : NPC_ENTITY;
    }
}
