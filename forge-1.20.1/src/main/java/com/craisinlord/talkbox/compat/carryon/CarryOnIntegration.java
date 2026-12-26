package com.craisinlord.talkbox.compat.carryon;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityTags;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

public final class CarryOnIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerInteractEvent.EntityInteract.class, CarryOnIntegration::protect);
    }

    private static void protect(PlayerInteractEvent.EntityInteract event) {
        if (!event.getEntity().isShiftKeyDown() || !event.getItemStack().isEmpty()) {
            return;
        }
        Entity target = event.getTarget();
        if (target.getTags().contains(AbilityTags.MOUNT) || target.getTags().contains(AbilityTags.PET)) {
            event.setCanceled(true);
        }
    }
}
