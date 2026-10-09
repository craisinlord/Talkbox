package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class TradeItems {
    public static final long TAG_CYCLE_MS = 1000L;
    public static final String TAG_PREFIX = "#";
    public static final int ICON_SIZE = 16;

    private final ClientPlatform platform;
    private final Map<TbId, ItemStack> items = new HashMap<>();
    private final Map<TbId, List<ItemStack>> tags = new HashMap<>();

    public TradeItems(ClientPlatform platform) {
        this.platform = platform;
    }

    public ItemStack cost(CostLine cost, long nowMs) {
        if (cost.isCurrency()) {
            return ItemStack.EMPTY;
        }
        if (cost.tag()) {
            List<ItemStack> options = tags.computeIfAbsent(cost.id(), TradeItems::tagItems);
            return options.isEmpty() ? new ItemStack(Items.BARRIER) : options.get((int) ((nowMs / TAG_CYCLE_MS) % options.size()));
        }
        return item(cost.id());
    }

    public ItemStack result(ResultLine result) {
        return result.isCurrency() ? ItemStack.EMPTY : item(result.id());
    }

    public Component costName(CostLine cost, long nowMs) {
        if (cost.isCurrency()) {
            return currency(cost.label(), cost.labelKey(), cost.id());
        }
        if (cost.tag()) {
            return Component.literal(TAG_PREFIX + cost.id());
        }
        return cost(cost, nowMs).getHoverName();
    }

    public Component resultName(ResultLine result) {
        return result.isCurrency() ? currency(result.label(), result.labelKey(), result.id()) : result(result).getHoverName();
    }

    public Component currency(String label, String labelKey, TbId id) {
        String fallback = label == null || label.isEmpty() ? id.toString() : label;
        if (labelKey != null && !labelKey.isEmpty()) {
            String translated = platform.translate(labelKey, fallback);
            return Component.literal(translated == null ? fallback : translated);
        }
        return Component.literal(fallback);
    }

    public void clear() {
        items.clear();
        tags.clear();
    }

    private ItemStack item(TbId id) {
        return items.computeIfAbsent(id, key -> BuiltInRegistries.ITEM.getOptional(McIds.toMc(key)).map(ItemStack::new)
                .orElseGet(() -> new ItemStack(Items.BARRIER)));
    }

    private static List<ItemStack> tagItems(TbId id) {
        List<ItemStack> result = new ArrayList<>();
        BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, McIds.toMc(id))).ifPresent(set -> {
            for (Holder<Item> holder : set) {
                result.add(new ItemStack(holder));
            }
        });
        return result;
    }
}
