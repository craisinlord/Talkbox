package com.craisinlord.talkbox.mc.item;

import com.craisinlord.talkbox.core.trigger.server.ItemRef;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class ItemDialogueData {
    private ItemDialogueData() {}

    public static Optional<ItemRef> read(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty()) {
            return Optional.empty();
        }
        return data.copyTag().getCompound(ItemRef.TAG).map(tag -> new ItemRef(
                tag.getString("dialogue").orElse(null),
                tag.getString("node").orElse(null),
                tag.getString("speaker").orElse(null),
                tag.getString("npc").orElse(null),
                tag.getString("sequence").orElse(null),
                tag.getIntOr("consume", 0)));
    }
}
