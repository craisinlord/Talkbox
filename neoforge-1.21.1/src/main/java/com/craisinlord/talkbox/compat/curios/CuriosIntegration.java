package com.craisinlord.talkbox.compat.curios;

import com.craisinlord.talkbox.core.ability.AbilityQueries;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.entity.NpcDeaths;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import top.theillusivec4.curios.api.event.DropRulesEvent;
import top.theillusivec4.curios.api.type.capability.ICurio;

public final class CuriosIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        NpcCurios curios = new NpcCurios();
        AbilityHooks.curios(curios);
        AbilityQueries.GLOBAL.curios(curios::wears);
        NeoForge.EVENT_BUS.addListener(CuriosIntegration::keepOnDeath);
        if (FMLEnvironment.dist.isClient()) {
            CuriosClient.register();
        }
    }

    private static void keepOnDeath(DropRulesEvent event) {
        if (NpcDeaths.keepsEquipment(event.getEntity(), event.getSource())) {
            event.addOverride(stack -> true, ICurio.DropRule.ALWAYS_KEEP);
        }
    }
}
