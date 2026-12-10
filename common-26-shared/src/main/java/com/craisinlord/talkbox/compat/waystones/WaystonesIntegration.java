package com.craisinlord.talkbox.compat.waystones;

import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class WaystonesIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        WaystoneLookup lookup = new WaystoneLookup();
        AbilityHooks.waystones(lookup);
        AbilityQueries.GLOBAL.waystones(lookup::activated);
    }
}
