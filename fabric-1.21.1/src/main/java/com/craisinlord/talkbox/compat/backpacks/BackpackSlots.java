package com.craisinlord.talkbox.compat.backpacks;

import com.craisinlord.talkbox.mc.server.PlayerItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

final class BackpackSlots implements PlayerItems.ExtraSlots {
    @Override
    public List<PlayerItems.Slot> slots(ServerPlayer player) {
        List<PlayerItems.Slot> slots = new ArrayList<>();
        PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, inventory, identifier, index) -> {
            if (backpack.has(ModCoreDataComponents.STORAGE_UUID.get())) {
                add(slots, BackpackWrapper.fromStack(backpack).getInventoryHandler());
            }
            return false;
        });
        return slots;
    }

    private static void add(List<PlayerItems.Slot> slots, InventoryHandler handler) {
        for (int index = 0; index < handler.getSlotCount(); index++) {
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
