package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.mc.McIds;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.arguments.item.ItemPredicateArgument;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ItemMatching {
    private static final int MAX_CACHED = 512;
    private static final char JSON_START = '{';
    private static final Predicate<ItemStack> NOTHING = stack -> false;

    private final MinecraftServer server;
    private final TbLog log;
    private final Map<ItemMatcher, Predicate<ItemStack>> predicates = new ConcurrentHashMap<>();

    public ItemMatching(MinecraftServer server, TbLog log) {
        this.server = server;
        this.log = log;
    }

    public void invalidate() {
        predicates.clear();
    }

    public Predicate<ItemStack> predicate(ItemMatcher matcher) {
        Predicate<ItemStack> cached = predicates.get(matcher);
        if (cached != null) {
            return cached;
        }
        Predicate<ItemStack> built = build(matcher);
        if (predicates.size() >= MAX_CACHED) {
            predicates.clear();
        }
        predicates.put(matcher, built);
        return built;
    }

    public Optional<ItemStack> template(ItemStackSpec spec) {
        Identifier id = McIds.toLocation(spec.item());
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) {
            log.warn("Unknown item " + id);
            return Optional.empty();
        }
        String components = spec.components();
        if (components == null || components.isBlank()) {
            return Optional.of(new ItemStack(item.get()));
        }
        if (isJson(components)) {
            return patch(components).map(patch -> {
                ItemStack stack = new ItemStack(item.get());
                stack.applyComponents(patch);
                return stack;
            });
        }
        try {
            return Optional.of(ItemArgument.item(buildContext()).parse(new StringReader(id + components.trim())).createItemStack(1));
        } catch (CommandSyntaxException e) {
            log.warn("Invalid item components for " + id + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    private Predicate<ItemStack> build(ItemMatcher matcher) {
        Identifier id = McIds.toLocation(matcher.id());
        Predicate<ItemStack> base = base(matcher, id);
        String components = matcher.components();
        if (components == null || components.isBlank()) {
            return base;
        }
        if (isJson(components)) {
            return patch(components).<Predicate<ItemStack>>map(patch -> base.and(stack -> matchesPatch(stack, patch))).orElse(NOTHING);
        }
        String text = (matcher.tag() ? "#" : "") + id + components.trim();
        try {
            return ItemPredicateArgument.itemPredicate(buildContext()).parse(new StringReader(text));
        } catch (CommandSyntaxException e) {
            log.warn("Invalid item predicate " + text + ": " + e.getMessage());
            return NOTHING;
        }
    }

    private Predicate<ItemStack> base(ItemMatcher matcher, Identifier id) {
        if (matcher.tag()) {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, id);
            return stack -> stack.is(tag);
        }
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) {
            log.warn("Unknown item " + id);
            return NOTHING;
        }
        Item resolved = item.get();
        return stack -> stack.is(resolved);
    }

    private Optional<DataComponentPatch> patch(String json) {
        try {
            return DataComponentPatch.CODEC
                    .parse(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(json))
                    .resultOrPartial(error -> log.warn("Invalid item components " + json + ": " + error));
        } catch (JsonParseException e) {
            log.warn("Invalid item components JSON " + json + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    private static boolean matchesPatch(ItemStack stack, DataComponentPatch patch) {
        DataComponentPatch.SplitResult split = patch.split();
        for (TypedDataComponent<?> expected : split.added()) {
            if (!Objects.equals(stack.get(expected.type()), expected.value())) {
                return false;
            }
        }
        for (DataComponentType<?> removed : split.removed()) {
            if (stack.has(removed)) {
                return false;
            }
        }
        return true;
    }

    private CommandBuildContext buildContext() {
        return CommandBuildContext.simple(server.registryAccess(), server.getWorldData().enabledFeatures());
    }

    private static boolean isJson(String components) {
        return components.trim().charAt(0) == JSON_START;
    }
}
