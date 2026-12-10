package com.craisinlord.talkbox.compat.ars;

import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class ArsIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityHooks.caster(SpellCast.System.ARS, new ArsCaster());
        AbilityQueries.GLOBAL.glyphs(new ArsMagic());
    }
}
