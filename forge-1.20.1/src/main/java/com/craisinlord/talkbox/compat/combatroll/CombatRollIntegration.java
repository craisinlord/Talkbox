package com.craisinlord.talkbox.compat.combatroll;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

public final class CombatRollIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        MinecraftForge.EVENT_BUS.addListener(CombatRollIntegration::dodge);
    }

    private static void dodge(LivingAttackEvent event) {
        if (CombatRollDodge.dodges(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }
}
