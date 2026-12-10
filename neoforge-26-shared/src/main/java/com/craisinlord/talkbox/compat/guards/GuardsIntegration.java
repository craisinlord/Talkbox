package com.craisinlord.talkbox.compat.guards;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import tallestegg.guardvillagers.common.entities.Guard;

public final class GuardsIntegration implements Integration {
    private static final GuardAlarm ALARM = new GuardAlarm(entity -> entity instanceof Guard);

    @Override
    public void register(TbLog log) {
        NeoForge.EVENT_BUS.addListener(GuardsIntegration::spareFriends);
        NeoForge.EVENT_BUS.addListener(GuardsIntegration::callGuards);
    }

    private static void spareFriends(LivingChangeTargetEvent event) {
        if (ALARM.spares(event.getEntity(), event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    private static void callGuards(LivingDamageEvent.Post event) {
        ALARM.damaged(event.getEntity(), event.getSource());
    }
}
