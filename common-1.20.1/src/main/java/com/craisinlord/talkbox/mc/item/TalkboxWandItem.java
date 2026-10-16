package com.craisinlord.talkbox.mc.item;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.registry.TalkboxContent;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class TalkboxWandItem extends Item {
    public static final String TOOLTIP_PRESET = "item.talkbox.wand.preset";
    public static final String TOOLTIP_NO_PRESET = "item.talkbox.wand.no_preset";
    public static final String TOOLTIP_USAGE = "item.talkbox.wand.usage";

    public TalkboxWandItem(Properties properties) {
        super(properties);
    }

    public static ItemStack withPreset(TbId npcOrNull) {
        ItemStack stack = new ItemStack(TalkboxObjects.wandItem());
        setPreset(stack, npcOrNull);
        return stack;
    }

    public static void setPreset(ItemStack stack, TbId npcOrNull) {
        if (npcOrNull == null) {
            stack.removeTagKey(TalkboxContent.WAND_NPC_TAG);
        } else {
            stack.getOrCreateTag().putString(TalkboxContent.WAND_NPC_TAG, npcOrNull.toString());
        }
    }

    public static Optional<TbId> preset(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TalkboxContent.WAND_NPC_TAG, Tag.TAG_STRING)) {
            return Optional.empty();
        }
        String raw = tag.getString(TalkboxContent.WAND_NPC_TAG);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(TbId.tryParse(raw, TbId.DEFAULT_NAMESPACE));
    }

    public static boolean isWand(ItemStack stack) {
        return stack.getItem() instanceof TalkboxWandItem;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return preset(stack).isPresent();
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        Optional<TbId> npc = preset(stack);
        if (npc.isPresent()) {
            tooltip.add(Component.translatableWithFallback(TOOLTIP_PRESET, "NPC: %s", npc.get().toString()).withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatableWithFallback(TOOLTIP_NO_PRESET, "No NPC preset: asks which NPC").withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatableWithFallback(TOOLTIP_USAGE, "Right-click: bind or unbind. Sneak: inspect. In the air: choose the preset").withStyle(ChatFormatting.DARK_GRAY));
    }
}
