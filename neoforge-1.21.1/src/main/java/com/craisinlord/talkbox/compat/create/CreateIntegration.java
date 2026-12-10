package com.craisinlord.talkbox.compat.create;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class CreateIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityHooks.seats(new CreateSeats());
    }
}
