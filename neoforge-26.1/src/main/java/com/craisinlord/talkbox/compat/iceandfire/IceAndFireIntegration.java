package com.craisinlord.talkbox.compat.iceandfire;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class IceAndFireIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityHooks.flight(new DragonFlight());
    }
}
