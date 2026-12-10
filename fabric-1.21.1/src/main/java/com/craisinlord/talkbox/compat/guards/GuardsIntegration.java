package com.craisinlord.talkbox.compat.guards;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.fabric.TargetVetoes;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public final class GuardsIntegration implements Integration {
    private static final ResourceLocation GUARD = ResourceLocation.fromNamespaceAndPath("guardvillagers", "guard");
    private static final GuardAlarm ALARM = new GuardAlarm(GuardsIntegration::guard);

    @Override
    public void register(TbLog log) {
        TargetVetoes.add(ALARM::spares);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            ALARM.damaged(entity, source);
            return true;
        });
    }

    private static boolean guard(Entity entity) {
        return entity != null && GUARD.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }
}
