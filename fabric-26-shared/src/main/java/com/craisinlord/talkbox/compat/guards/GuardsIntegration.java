package com.craisinlord.talkbox.compat.guards;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.fabric.TargetVetoes;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

public final class GuardsIntegration implements Integration {
    private static final Identifier GUARD = Identifier.fromNamespaceAndPath("guardvillagers", "guard");
    private static final GuardAlarm ALARM = new GuardAlarm(GuardsIntegration::guard);

    @Override
    public void register(TbLog log) {
        TargetVetoes.add(ALARM::spares);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (!blocked) {
                ALARM.damaged(entity, source);
            }
        });
    }

    private static boolean guard(Entity entity) {
        return entity != null && GUARD.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }
}
