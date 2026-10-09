package com.craisinlord.talkbox.mc.item;

import com.craisinlord.talkbox.core.trigger.server.ItemRef;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class ItemDialogueData {
    private ItemDialogueData() {}

    public static Optional<ItemRef> read(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty() || !data.contains(ItemRef.TAG)) {
            return Optional.empty();
        }
        CompoundTag root = data.copyTag();
        if (!root.contains(ItemRef.TAG, Tag.TAG_COMPOUND)) {
            return Optional.empty();
        }
        CompoundTag tag = root.getCompound(ItemRef.TAG);
        return Optional.of(new ItemRef(text(tag, "dialogue"), text(tag, "node"), text(tag, "speaker"), text(tag, "npc"),
                text(tag, "sequence"), tag.getInt("consume")));
    }

    private static String text(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : null;
    }
}
