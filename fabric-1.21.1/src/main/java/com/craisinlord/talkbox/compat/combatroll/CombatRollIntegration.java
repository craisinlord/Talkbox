package com.craisinlord.talkbox.compat.combatroll;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

public final class CombatRollIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !CombatRollDodge.dodges(entity, source));
    }
}
