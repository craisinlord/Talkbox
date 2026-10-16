package com.craisinlord.talkbox.mc.item;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import java.util.function.Consumer;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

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
            stack.remove(TalkboxObjects.wandNpcComponent());
        } else {
            stack.set(TalkboxObjects.wandNpcComponent(), npcOrNull.toString());
        }
    }

    public static Optional<TbId> preset(ItemStack stack) {
        String raw = stack.get(TalkboxObjects.wandNpcComponent());
        if (raw == null || raw.isEmpty()) {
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
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        Optional<TbId> npc = preset(stack);
        if (npc.isPresent()) {
            tooltip.accept(Component.translatableWithFallback(TOOLTIP_PRESET, "NPC: %s", npc.get().toString()).withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.accept(Component.translatableWithFallback(TOOLTIP_NO_PRESET, "No NPC preset: asks which NPC").withStyle(ChatFormatting.GRAY));
        }
        tooltip.accept(Component.translatableWithFallback(TOOLTIP_USAGE, "Right-click: bind or unbind. Sneak: inspect. In the air: choose the preset").withStyle(ChatFormatting.DARK_GRAY));
    }
}
