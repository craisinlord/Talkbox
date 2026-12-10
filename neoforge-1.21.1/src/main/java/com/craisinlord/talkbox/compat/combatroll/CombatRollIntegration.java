package com.craisinlord.talkbox.compat.combatroll;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public final class CombatRollIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        NeoForge.EVENT_BUS.addListener(CombatRollIntegration::dodge);
    }

    private static void dodge(LivingIncomingDamageEvent event) {
        if (CombatRollDodge.dodges(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }
}
