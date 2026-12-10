package com.craisinlord.talkbox.compat.accessories;

import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.fabric.FabricSide;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;

public final class AccessoriesIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        NpcAccessories accessories = new NpcAccessories();
        AbilityHooks.curios(accessories);
        AbilityQueries.GLOBAL.curios(accessories::wears);
        if (FabricSide.client()) {
            AccessoriesClient.register();
        }
    }
}
