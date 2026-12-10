package com.craisinlord.talkbox.compat.guards;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import tallestegg.guardvillagers.entities.Guard;

public final class GuardsIntegration implements Integration {
    private static final GuardAlarm ALARM = new GuardAlarm(entity -> entity instanceof Guard);

    @Override
    public void register(TbLog log) {
        MinecraftForge.EVENT_BUS.addListener(GuardsIntegration::spareFriends);
        MinecraftForge.EVENT_BUS.addListener(GuardsIntegration::callGuards);
    }

    private static void spareFriends(LivingChangeTargetEvent event) {
        if (ALARM.spares(event.getEntity(), event.getNewTarget())) {
            event.setCanceled(true);
        }
    }

    private static void callGuards(LivingDamageEvent event) {
        ALARM.damaged(event.getEntity(), event.getSource());
    }
}
