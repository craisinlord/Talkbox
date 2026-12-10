package com.craisinlord.talkbox.compat.familiars;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class FamiliarsIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityHooks.pets(new FamiliarPets());
    }
}
