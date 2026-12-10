package com.craisinlord.talkbox.compat.backpacks;

import com.craisinlord.talkbox.mc.server.PlayerItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;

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
                    handler.extractItem(slot, amount, false);
                }
            });
        }
    }
}
