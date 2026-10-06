package com.craisinlord.talkbox.core.npc;

import com.craisinlord.talkbox.core.content.NpcDefinition;

public record NpcDamageRule(double multiplier, boolean canDie) {
    public static final NpcDamageRule NONE = new NpcDamageRule(1.0, true);

    public static NpcDamageRule of(NpcDefinition npc) {
        return new NpcDamageRule(npc.behavior().damageMultiplier(), npc.behavior().canDie());
    }

    public float scale(float amount) {
        return multiplier == 1.0 ? amount : (float) (amount * multiplier);
    }
}
