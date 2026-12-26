package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.mc.McIds;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.ItemAllocation;
import com.craisinlord.talkbox.core.world.ItemGroup;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

public final class PlayerItems {
    public interface Slot {
        ItemStack stack();

        void shrink(int amount);
    }

    public interface ExtraSlots {
        List<Slot> slots(ServerPlayer player);
    }

    private static final List<ExtraSlots> EXTRAS = new CopyOnWriteArrayList<>();
    private static final Set<ExtraSlots> WARNED = ConcurrentHashMap.newKeySet();

    private PlayerItems() {}

    public static void extraSlots(ExtraSlots source) {
        EXTRAS.add(source);
    }

    private static List<Slot> slots(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        List<Slot> slots = new ArrayList<>(inventory.getContainerSize());
        for (int index = 0; index < inventory.getContainerSize(); index++) {
            int slot = index;
            slots.add(new Slot() {
                @Override
                public ItemStack stack() {
                    return inventory.getItem(slot);
                }

                @Override
                public void shrink(int amount) {
                    inventory.getItem(slot).shrink(amount);
                }
            });
        }
        slots.addAll(storedSlots(player));
        return slots;
    }

    private static List<Slot> storedSlots(ServerPlayer player) {
        List<Slot> slots = new ArrayList<>();
        for (ExtraSlots source : EXTRAS) {
            try {
                slots.addAll(source.slots(player));
            } catch (LinkageError e) {
                EXTRAS.remove(source);
                Talkbox.LOGGER.warn("Talkbox can no longer look into {}", source.getClass().getSimpleName(), e);
            } catch (RuntimeException e) {
                if (WARNED.add(source)) {
                    Talkbox.LOGGER.warn("Talkbox could not look into {}; more failures are not logged", source.getClass().getSimpleName(), e);
                }
            }
        }
        return slots;
    }

    public static int count(ServerPlayer player, Predicate<ItemStack> predicate) {
        return count(slots(player), predicate);
    }

    public static int countStored(ServerPlayer player, Predicate<ItemStack> predicate) {
        return count(storedSlots(player), predicate);
    }

    private static int count(List<Slot> slots, Predicate<ItemStack> predicate) {
        int total = 0;
        for (Slot slot : slots) {
            ItemStack stack = slot.stack();
            if (!stack.isEmpty() && predicate.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static int take(ServerPlayer player, Predicate<ItemStack> predicate, int count) {
        int remaining = count;
        for (Slot slot : slots(player)) {
            if (remaining <= 0) {
                break;
            }
            ItemStack stack = slot.stack();
            if (stack.isEmpty() || !predicate.test(stack)) {
                continue;
            }
            int taken = Math.min(remaining, stack.getCount());
            slot.shrink(taken);
            remaining -= taken;
        }
        if (remaining != count) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
        return count - remaining;
    }

    public static boolean takeAll(ServerPlayer player, List<Predicate<ItemStack>> predicates, int[] counts) {
        List<Slot> slots = slots(player);
        int[] available = new int[slots.size()];
        boolean[][] matches = new boolean[predicates.size()][available.length];
        for (int slot = 0; slot < available.length; slot++) {
            ItemStack stack = slots.get(slot).stack();
            available[slot] = stack.getCount();
            for (int take = 0; take < matches.length; take++) {
                matches[take][slot] = !stack.isEmpty() && predicates.get(take).test(stack);
            }
        }
        Optional<int[][]> solved = ItemAllocation.solve(counts, available, matches);
        if (solved.isEmpty()) {
            return false;
        }
        for (int[] taken : solved.get()) {
            for (int slot = 0; slot < taken.length; slot++) {
                if (taken[slot] > 0) {
                    slots.get(slot).shrink(taken[slot]);
                }
            }
        }
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        return true;
    }

    public static List<ItemGroup> find(ServerPlayer player, Predicate<ItemStack> predicate, int count) {
        Map<Item, Integer> amounts = new LinkedHashMap<>();
        Map<Item, Set<TbId>> tags = new HashMap<>();
        int remaining = count;
        for (Slot slot : slots(player)) {
            if (remaining <= 0) {
                break;
            }
            ItemStack stack = slot.stack();
            if (stack.isEmpty() || !predicate.test(stack)) {
                continue;
            }
            int amount = Math.min(remaining, stack.getCount());
            remaining -= amount;
            amounts.merge(stack.getItem(), amount, Integer::sum);
            tags.computeIfAbsent(stack.getItem(),
                    item -> stack.typeHolder().tags().map(tag -> McIds.fromLocation(tag.location())).collect(Collectors.toSet()));
        }
        List<ItemGroup> groups = new ArrayList<>();
        amounts.forEach((item, amount) -> groups.add(
                new ItemGroup(McIds.fromLocation(BuiltInRegistries.ITEM.getKey(item)), tags.get(item), amount)));
        return groups;
    }

    public static ReceivedItem received(ItemStack stack, int count) {
        Component name = stack.getHoverName();
        String label = null;
        if (!name.equals(new ItemStack(stack.getItem()).getHoverName())) {
            boolean plainKey = name.getSiblings().isEmpty() && name.getContents() instanceof TranslatableContents text && text.getArgs().length == 0;
            label = plainKey ? ((TranslatableContents) name.getContents()).getKey() : name.getString();
        }
        return new ReceivedItem(McIds.fromLocation(BuiltInRegistries.ITEM.getKey(stack.getItem())), count, label);
    }

    public static void give(ServerPlayer player, ItemStack template, int count) {
        int remaining = count;
        int maxStack = Math.max(1, template.getMaxStackSize());
        while (remaining > 0) {
            int amount = Math.min(remaining, maxStack);
            give(player, template.copyWithCount(amount));
            remaining -= amount;
        }
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            ItemEntity dropped = ItemDrops.drop(player, stack);
            if (dropped != null) {
                dropped.setNoPickUpDelay();
                dropped.setTarget(player.getUUID());
            }
        }
        player.containerMenu.broadcastChanges();
    }
}
