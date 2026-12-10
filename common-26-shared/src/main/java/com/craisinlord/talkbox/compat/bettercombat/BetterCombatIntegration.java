package com.craisinlord.talkbox.compat.bettercombat;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class BetterCombatIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityHooks.melee(new WeaponMelee());
    }
}
