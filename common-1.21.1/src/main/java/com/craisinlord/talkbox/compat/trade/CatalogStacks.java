package com.craisinlord.talkbox.compat.trade;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.trade.net.CatalogTable;
import com.craisinlord.talkbox.core.trade.net.CostLine;
import com.craisinlord.talkbox.core.trade.net.ResultLine;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CatalogStacks {
    public static final String CATEGORY_KEY = "talkbox.compat.trade.category";
    public static final String CATEGORY_FALLBACK = "Talkbox Trades";
    private static final int MAX_STACK_COUNT = 99;

    private CatalogStacks() {}

    public static Component categoryName() {
        return Component.translatableWithFallback(CATEGORY_KEY, CATEGORY_FALLBACK);
    }

    public static List<ItemStack> cost(CostLine line) {
        if (line.isCurrency()) {
            return List.of();
        }
        int count = count(line.amount());
        List<ItemStack> stacks = new ArrayList<>();
        if (line.tag()) {
            BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, McIds.toMc(line.id()))).ifPresent(set -> {
                for (Holder<Item> holder : set) {
                    if (holder.value() != Items.AIR) {
                        stacks.add(new ItemStack(holder.value(), count));
                    }
                }
            });
            return stacks;
        }
        ItemStack stack = stack(line.id(), count, line.components());
        if (!stack.isEmpty()) {
            stacks.add(stack);
        }
        return stacks;
    }

    public static ItemStack result(ResultLine line) {
        return line.isCurrency() ? ItemStack.EMPTY : stack(line.id(), count(line.amount()), line.components());
    }

    public static Component title(CatalogTable table) {
        Component title = text(table.title(), table.titleKey());
        if (!table.hasNpc()) {
            return title.getString().isEmpty() ? Component.literal(table.tradeId().toString()) : title;
        }
        Component npc = text(table.npcName() == null ? table.npc().toString() : table.npcName(), table.npcNameKey());
        if (title.getString().isEmpty()) {
            return npc;
        }
        return Component.translatableWithFallback("talkbox.compat.trade.npc_title", "%s: %s", npc, title);
    }

    public static Component text(String text, String key) {
        String fallback = text == null ? "" : text;
        return key == null || key.isEmpty() ? Component.literal(fallback) : Component.translatableWithFallback(key, fallback);
    }

    public static Component currencyCost(CostLine line) {
        return Component.literal("-" + amount(line.amount()) + " ").append(text(label(line.label(), line.id()), line.labelKey()));
    }

    public static Component currencyResult(ResultLine line) {
        return Component.literal("+" + amount(line.amount()) + " ").append(text(label(line.label(), line.id()), line.labelKey()));
    }

    public static String amount(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String label(String label, TbId id) {
        return label == null || label.isEmpty() ? id.toString() : label;
    }

    private static int count(long amount) {
        return (int) Math.max(1, Math.min(MAX_STACK_COUNT, amount));
    }

    private static ItemStack stack(TbId id, int count, String components) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(McIds.toMc(id));
        if (item.isEmpty() || item.get() == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item.get(), count);
        if (components != null && components.trim().startsWith("{")) {
            patch(components).ifPresent(stack::applyComponents);
        }
        return stack;
    }

    private static Optional<DataComponentPatch> patch(String json) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return Optional.empty();
        }
        try {
            return DataComponentPatch.CODEC
                    .parse(minecraft.level.registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(json))
                    .result();
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
