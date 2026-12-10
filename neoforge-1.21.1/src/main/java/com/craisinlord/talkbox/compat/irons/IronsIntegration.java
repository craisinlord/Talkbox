package com.craisinlord.talkbox.compat.irons;

import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class IronsIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        AbilityHooks.caster(SpellCast.System.IRONS, new IronsCaster());
        AbilityQueries.GLOBAL.spells(new IronsMagic());
    }
}
