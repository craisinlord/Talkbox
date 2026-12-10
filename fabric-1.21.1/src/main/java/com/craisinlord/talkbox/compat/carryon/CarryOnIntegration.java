package com.craisinlord.talkbox.compat.carryon;

import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityTags;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;

public final class CarryOnIntegration implements Integration {
    private static final ResourceLocation BEFORE_CARRY_ON = ResourceLocation.fromNamespaceAndPath("talkbox", "before_carry_on");

    @Override
    public void register(TbLog log) {
        UseEntityCallback.EVENT.addPhaseOrdering(BEFORE_CARRY_ON, Event.DEFAULT_PHASE);
        UseEntityCallback.EVENT.register(BEFORE_CARRY_ON, (player, level, hand, entity, hit) -> {
            if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) {
                return InteractionResult.PASS;
            }
            if (entity.getTags().contains(AbilityTags.MOUNT) || entity.getTags().contains(AbilityTags.PET)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }
}
