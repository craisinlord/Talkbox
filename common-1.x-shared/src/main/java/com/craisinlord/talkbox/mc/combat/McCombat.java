package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.core.combat.CombatStage;
import com.craisinlord.talkbox.mc.server.McServerPlatform;

public final class McCombat {
    private McCombat() {}

    public static CombatStage stage(McServerPlatform platform) {
        return new McCombatStage(platform);
    }
}
