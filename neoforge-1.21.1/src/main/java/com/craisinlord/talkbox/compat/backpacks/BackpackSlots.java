package com.craisinlord.talkbox.compat.backpacks;

import com.craisinlord.talkbox.mc.server.PlayerItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;

final class BackpackSlots implements PlayerItems.ExtraSlots {
    private static final ResourceLocation LINKED = ResourceLocation.fromNamespaceAndPath("sophisticatedcore", "linked_storage_endpoint");

    @Override
    public List<PlayerItems.Slot> slots(ServerPlayer player) {
        List<PlayerItems.Slot> slots = new ArrayList<>();
        DataComponentType<?> linked = BuiltInRegistries.DATA_COMPONENT_TYPE.get(LINKED);
        Set<IItemHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, inventory, identifier, index) -> {
            if (backpack.has(ModCoreDataComponents.STORAGE_UUID.get()) || linked != null && backpack.has(linked)) {
                IItemHandler contents = contents(backpack);
                if (contents != null && seen.add(contents)) {
                    add(slots, contents);
                }
            }
            return false;
        });
        return slots;
    }

    private static IItemHandler contents(ItemStack backpack) {
        try {
            return BackpackWrapper.fromStack(backpack).getInventoryHandler();
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private static void add(List<PlayerItems.Slot> slots, IItemHandler handler) {
        for (int index = 0; index < handler.getSlots(); index++) {
            int slot = index;
            slots.add(new PlayerItems.Slot() {
                @Override
                public ItemStack stack() {
                    return handler.getStackInSlot(slot);
                }

                @Override
                public void shrink(int amount) {
                    int left = amount;
                    int taken;
                    do {
                        taken = handler.extractItem(slot, left, false).getCount();
                        left -= taken;
                    } while (left > 0 && taken > 0);
                }
            });
        }
    }
}
