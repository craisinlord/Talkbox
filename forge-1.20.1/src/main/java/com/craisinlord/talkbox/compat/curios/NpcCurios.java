package com.craisinlord.talkbox.compat.curios;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.compat.OnlinePlayers;
import com.craisinlord.talkbox.core.ability.CurioSpec;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

final class NpcCurios implements AbilityHooks.Curios {
    @Override
    public void equip(LivingEntity wearer, List<CurioSpec> curios, Function<CurioSpec, ItemStack> stacks) {
        CuriosApi.getCuriosInventory(wearer).ifPresent(inventory -> {
            for (ICurioStacksHandler handler : inventory.getCurios().values()) {
                for (int i = 0; i < handler.getSlots(); i++) {
                    if (!handler.getStacks().getStackInSlot(i).isEmpty()) {
                        handler.getStacks().setStackInSlot(i, ItemStack.EMPTY);
                    }
                }
            }
            Map<String, Integer> used = new HashMap<>();
            for (CurioSpec spec : curios) {
                ItemStack stack = stacks.apply(spec);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                int index = used.getOrDefault(spec.slot(), 0);
                if (fits(inventory, spec.slot(), index)) {
                    inventory.setEquippedCurio(spec.slot(), index, stack.copy());
                    used.put(spec.slot(), index + 1);
                }
            }
        });
    }

    boolean wears(UUID player, TbId item, String slot) {
        ServerPlayer online = OnlinePlayers.get(player);
        if (online == null) {
            return false;
        }
        ResourceLocation wanted = McIds.toMc(item);
        Predicate<ItemStack> matches = stack -> wanted.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        return CuriosApi.getCuriosInventory(online).resolve()
                .map(inventory -> slot == null || slot.isBlank() ? inventory.findFirstCurio(matches).isPresent() : inSlot(inventory, slot, matches))
                .orElse(false);
    }

    private static boolean inSlot(ICuriosItemHandler inventory, String slot, Predicate<ItemStack> matches) {
        return inventory.getStacksHandler(slot).map(handler -> {
            for (int i = 0; i < handler.getSlots(); i++) {
                if (matches.test(handler.getStacks().getStackInSlot(i))) {
                    return true;
                }
            }
            return false;
        }).orElse(false);
    }

    private static boolean fits(ICuriosItemHandler inventory, String slot, int index) {
        return inventory.getStacksHandler(slot).map(handler -> index < handler.getSlots()).orElse(false);
    }
}
