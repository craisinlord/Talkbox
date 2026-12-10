package com.craisinlord.talkbox.compat.accessories;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.ability.CurioSpec;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import io.wispforest.accessories.api.AccessoriesCapability;
import io.wispforest.accessories.api.AccessoriesContainer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

final class NpcAccessories implements AbilityHooks.Curios {
    private static final Map<String, String> CURIOS_SLOTS = Map.of(
            "head", "hat",
            "body", "cape",
            "bracelet", "wrist",
            "hands", "hand",
            "curio", "charm");

    static String slot(String curiosSlot) {
        String name = curiosSlot.strip().toLowerCase(Locale.ROOT);
        return CURIOS_SLOTS.getOrDefault(name, name);
    }

    @Override
    public void equip(LivingEntity wearer, List<CurioSpec> curios, Function<CurioSpec, ItemStack> stacks) {
        AccessoriesCapability capability = AccessoriesCapability.get(wearer);
        if (capability == null) {
            return;
        }
        for (AccessoriesContainer container : capability.getContainers().values()) {
            Container items = container.getAccessories();
            boolean cleared = false;
            for (int i = 0; i < items.getContainerSize(); i++) {
                if (!items.getItem(i).isEmpty()) {
                    items.setItem(i, ItemStack.EMPTY);
                    cleared = true;
                }
            }
            if (cleared) {
                container.markChanged();
            }
        }
        Map<String, Integer> used = new HashMap<>();
        for (CurioSpec spec : curios) {
            ItemStack stack = stacks.apply(spec);
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            String slot = slot(spec.slot());
            AccessoriesContainer container = capability.getContainers().get(slot);
            int index = used.getOrDefault(slot, 0);
            if (container != null && index < container.getSize()) {
                container.getAccessories().setItem(index, stack.copy());
                container.markChanged();
                used.put(slot, index + 1);
            }
        }
    }

    boolean wears(UUID player, TbId item, String slot) {
        ServerPlayer online = Talkbox.runtime().server().map(server -> server.getPlayerList().getPlayer(player)).orElse(null);
        if (online == null) {
            return false;
        }
        AccessoriesCapability capability = AccessoriesCapability.get(online);
        if (capability == null) {
            return false;
        }
        ResourceLocation wanted = McIds.toMc(item);
        Predicate<ItemStack> matches = stack -> !stack.isEmpty() && wanted.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (slot == null || slot.isBlank()) {
            return capability.isEquipped(matches);
        }
        AccessoriesContainer container = capability.getContainers().get(slot(slot));
        if (container == null) {
            return false;
        }
        Container items = container.getAccessories();
        for (int i = 0; i < items.getContainerSize(); i++) {
            if (matches.test(items.getItem(i))) {
                return true;
            }
        }
        return false;
    }
}
