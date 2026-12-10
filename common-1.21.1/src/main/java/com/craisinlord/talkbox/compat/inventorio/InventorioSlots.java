package com.craisinlord.talkbox.compat.inventorio;

import com.craisinlord.talkbox.mc.server.PlayerItems;
import de.rubixdev.inventorio.api.InventorioAPI;
import de.rubixdev.inventorio.player.PlayerInventoryAddon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class InventorioSlots implements PlayerItems.ExtraSlots {
    @Override
    public List<PlayerItems.Slot> slots(ServerPlayer player) {
        PlayerInventoryAddon addon = InventorioAPI.getInventoryAddon(player);
        if (addon == null) {
            return List.of();
        }
        List<PlayerItems.Slot> slots = new ArrayList<>();
        add(slots, addon, addon.utilityBelt);
        add(slots, addon, addon.toolBelt);
        add(slots, addon, addon.deepPockets);
        return slots;
    }

    private static void add(List<PlayerItems.Slot> slots, PlayerInventoryAddon addon, List<ItemStack> stacks) {
        for (int index = 0; index < stacks.size(); index++) {
            int slot = index;
            slots.add(new PlayerItems.Slot() {
                @Override
                public ItemStack stack() {
                    return stacks.get(slot);
                }

                @Override
                public void shrink(int amount) {
                    stacks.get(slot).shrink(amount);
                    addon.setChanged();
                }
            });
        }
    }
}
