package com.craisinlord.talkbox.compat.backpacks;

import com.craisinlord.talkbox.mc.server.PlayerItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;

final class BackpackSlots implements PlayerItems.ExtraSlots {
    @Override
    public List<PlayerItems.Slot> slots(ServerPlayer player) {
        List<PlayerItems.Slot> slots = new ArrayList<>();
        PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, inventory, identifier, index) -> {
            backpack.getCapability(CapabilityBackpackWrapper.getCapabilityInstance())
                    .filter(wrapper -> wrapper.getContentsUuid().isPresent())
                    .ifPresent(wrapper -> add(slots, wrapper.getInventoryHandler()));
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
