package com.craisinlord.talkbox.core.combat.load;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.content.NpcDefinition;

public final class CombatLint {
    public static final TbId NPC_ENTITY = TbId.talkbox("npc");

    private CombatLint() {}

    public static void checkNpc(NpcDefinition npc, ParseContext ctx) {
        CombatSpec combat = npc.combat();
        if (combat == null) {
            return;
        }
        boolean invulnerable = npc.behavior().invulnerable();
        if (invulnerable && combat.side() == CombatSide.HOSTILE) {
            ctx.warn("A hostile NPC that is invulnerable can never be beaten; add \"behavior\": {\"invulnerable\": false}");
        }
        if (combat.downed() != null && combat.downed().escapes() && !combat.downed().escape().hides()) {
            ctx.at("downed").at("escape").info("\"hide_for\": 0 without \"hide_until\": the NPC goes home at once and is not hidden");
        }
        if (invulnerable && combat.downed() != null) {
            ctx.at("downed").info("\"downed\" has no effect while the NPC is invulnerable; add \"behavior\": {\"invulnerable\": false}");
        }
        if (combat.downed() != null && !npc.behavior().canDie()) {
            ctx.at("downed").info("\"downed\" is checked before \"can_die\": false, so the NPC kneels before it would stop at half a heart");
        }
        NpcDefinition.AutoBind bind = npc.autoBind();
        if (bind != null && !NPC_ENTITY.equals(bind.entityType())) {
            ctx.warn("\"combat\" only works on talkbox:npc entities; " + bind.entityType() + " keeps its own AI");
        }
    }
}
