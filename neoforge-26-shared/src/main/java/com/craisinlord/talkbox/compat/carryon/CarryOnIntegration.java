package com.craisinlord.talkbox.compat.carryon;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityTags;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class CarryOnIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CarryOnIntegration::protect);
    }

    private static void protect(PlayerInteractEvent.EntityInteract event) {
        if (!event.getEntity().isShiftKeyDown() || !event.getItemStack().isEmpty()) {
            return;
        }
        Entity target = event.getTarget();
        if (target.entityTags().contains(AbilityTags.MOUNT) || target.entityTags().contains(AbilityTags.PET)) {
            event.setCanceled(true);
        }
    }
}
