package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

public final class NpcAttackHooks {
    private NpcAttackHooks() {}

    public static boolean post(TalkboxNpcEntity npc, Entity victim, TbId event, CombatOrders orders) {
        TalkboxEvents events = TalkboxEvents.GLOBAL;
        if (!events.hasListeners()) {
            return false;
        }
        TbId npcId = TbId.tryParse(npc.npcId(), TbId.DEFAULT_NAMESPACE);
        TbId victimType = McIds.fromLocation(EntityType.getKey(victim.getType()));
        return events.npcAttack(event, npcId, npc.getUUID(), victim.getUUID(), victimType, orders.spec().role().serializedName(),
                orders.side().serializedName(), orders.leader(), orders.battle());
    }
}
