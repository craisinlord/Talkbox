package com.craisinlord.talkbox.compat.curios;

import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import net.minecraftforge.fml.loading.FMLEnvironment;

public final class CuriosIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        NpcCurios curios = new NpcCurios();
        AbilityHooks.curios(curios);
        AbilityQueries.GLOBAL.curios(curios::wears);
        if (FMLEnvironment.dist.isClient()) {
            CuriosClient.register();
        }
    }
}
