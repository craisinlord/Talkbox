package com.craisinlord.talkbox.mc.interact;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.npc.AutoBinds;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.wand.WandTarget;
import com.craisinlord.talkbox.mc.TalkboxPermissions;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.mc.binding.AutoBinder;
import com.craisinlord.talkbox.mc.binding.BlockHandles;
import com.craisinlord.talkbox.mc.entity.NpcProtection;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.mc.item.TalkboxWandItem;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class WandActions {
    public static final double PICK_RANGE = 16.0;
    private static final long REPEAT_NANOS = 250_000_000L;
    private static final int PRUNE_SIZE = 64;
    private static final String NO_PICKER = "The NPC list could not be opened; is Talkbox installed on your client?";
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    private WandActions() {}

    public static InteractionResult useOnEntity(TalkboxRuntime runtime, ServerPlayer player, ItemStack wand, LivingEntity target) {
        if (repeated(player)) {
            return InteractionResult.SUCCESS;
        }
        if (!checkPermission(runtime, player)) {
            return InteractionResult.FAIL;
        }
        Optional<TbId> preset = TalkboxWandItem.preset(wand);
        if (player.isSecondaryUseActive()) {
            Feedback.send(player, inspect(runtime, target, preset));
            return InteractionResult.SUCCESS;
        }
        if (preset.isEmpty()) {
            openPicker(runtime, player, WandTarget.entity(target.getStringUUID()), describe(target), runtime.bindings().get(target).orElse(null));
            return InteractionResult.SUCCESS;
        }
        Feedback.send(player, toggle(runtime, target, preset.get()));
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult useOnBlock(TalkboxRuntime runtime, ServerPlayer player, ItemStack wand, Level level, BlockPos pos) {
        if (repeated(player)) {
            return InteractionResult.SUCCESS;
        }
        if (!checkPermission(runtime, player)) {
            return InteractionResult.FAIL;
        }
        String handle = BlockHandles.of(level, pos);
        boolean inspect = player.isSecondaryUseActive();
        TbId npc = TalkboxWandItem.preset(wand).orElse(null);
        if (!inspect && npc == null) {
            openPicker(runtime, player, WandTarget.block(handle), level.getBlockState(pos).getBlock().getName().getString(),
                    runtime.hooks().blockBinding(handle).orElse(null));
            return InteractionResult.SUCCESS;
        }
        wandBlock(runtime, player, handle, npc, inspect);
        return InteractionResult.SUCCESS;
    }

    public static void useInAir(TalkboxRuntime runtime, ServerPlayer player, ItemStack wand) {
        if (!repeated(player) && checkPermission(runtime, player)) {
            openPicker(runtime, player, WandTarget.WAND, "", TalkboxWandItem.preset(wand).orElse(null));
        }
    }

    public static void pick(TalkboxRuntime runtime, ServerPlayer player, WandTarget target, TbId npcOrNull) {
        ItemStack wand = TalkboxWandItem.isWand(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem();
        if (!TalkboxWandItem.isWand(wand)) {
            Feedback.send(player, CommandFeedback.error("Hold the Talkbox Wand to do that"));
            return;
        }
        switch (target.kind()) {
            case WAND -> {
                TalkboxWandItem.setPreset(wand, npcOrNull);
                Feedback.send(player, CommandFeedback.ok(npcOrNull == null ? "Cleared the wand's NPC preset" : "The wand now binds " + npcOrNull));
            }
            case ENTITY -> pickEntity(runtime, player, target.handle(), npcOrNull);
            case BLOCK -> pickBlock(runtime, player, target.handle(), npcOrNull);
        }
    }

    private static void pickEntity(TalkboxRuntime runtime, ServerPlayer player, String handle, TbId npcOrNull) {
        Entity entity = player.level() instanceof ServerLevel level ? level.getEntity(UUID.fromString(handle)) : null;
        if (entity == null || entity.isRemoved() || player.distanceToSqr(entity) > PICK_RANGE * PICK_RANGE) {
            Feedback.send(player, CommandFeedback.error("That entity is too far away or gone"));
        } else {
            Feedback.send(player, npcOrNull == null ? unbind(runtime, entity) : bind(runtime, entity, npcOrNull));
        }
    }

    private static void pickBlock(TalkboxRuntime runtime, ServerPlayer player, String handle, TbId npcOrNull) {
        Optional<BlockHandles.Location> location = BlockHandles.parse(handle);
        if (location.isEmpty() || !location.get().dimension().equals(player.level().dimension())
                || player.distanceToSqr(Vec3.atCenterOf(location.get().pos())) > PICK_RANGE * PICK_RANGE) {
            Feedback.send(player, CommandFeedback.error("That block is too far away"));
            return;
        }
        TbId current = runtime.hooks().blockBinding(handle).orElse(null);
        if (npcOrNull == null && current == null) {
            Feedback.send(player, CommandFeedback.error("That block is not bound to an NPC"));
        } else if (npcOrNull != null && npcOrNull.equals(current)) {
            Feedback.send(player, CommandFeedback.ok("That block is already bound to " + npcOrNull));
        } else {
            wandBlock(runtime, player, handle, npcOrNull == null ? current : npcOrNull, false);
        }
    }

    private static void wandBlock(TalkboxRuntime runtime, ServerPlayer player, String handle, TbId npc, boolean inspect) {
        CommandFeedback[] result = new CommandFeedback[1];
        runtime.safely("wandBlock", hooks -> result[0] = hooks.wandBlock(Feedback.actor(player), handle, npc, inspect));
        Feedback.send(player, result[0] == null ? CommandFeedback.error("Block binding failed; see the server log") : result[0]);
    }

    private static void openPicker(TalkboxRuntime runtime, ServerPlayer player, WandTarget target, String label, TbId current) {
        boolean[] opened = new boolean[1];
        runtime.safely("openNpcPicker", hooks -> opened[0] = hooks.openNpcPicker(player.getUUID(), target, label, current));
        if (!opened[0]) {
            Feedback.send(player, CommandFeedback.error(NO_PICKER));
        }
    }

    private static boolean repeated(ServerPlayer player) {
        long now = System.nanoTime();
        if (LAST_USE.size() > PRUNE_SIZE) {
            LAST_USE.values().removeIf(time -> now - time >= REPEAT_NANOS);
        }
        Long last = LAST_USE.put(player.getUUID(), now);
        return last != null && now - last < REPEAT_NANOS;
    }

    public static CommandFeedback toggle(TalkboxRuntime runtime, LivingEntity target, TbId npc) {
        Optional<TbId> current = runtime.bindings().get(target);
        String name = describe(target);
        if (current.isPresent() && current.get().equals(npc)) {
            runtime.bindings().clear(target);
            notifyChanged(runtime, target, null);
            return unbound(runtime, target, "Unbound " + name + " from " + npc);
        }
        return bind(runtime, target, npc);
    }

    public static CommandFeedback bind(TalkboxRuntime runtime, Entity target, TbId npc) {
        if (!runtime.bindings().set(target, npc)) {
            return CommandFeedback.error(describe(target) + " is not a living entity and cannot be an NPC");
        }
        target.removeTag(AutoBinds.NO_AUTO_BIND_TAG);
        notifyChanged(runtime, target, npc);
        List<String> lines = new ArrayList<>();
        lines.add("Bound " + describe(target) + " to " + npc);
        unknownWarning(runtime, npc).ifPresent(lines::add);
        return new CommandFeedback(true, lines);
    }

    public static CommandFeedback unbind(TalkboxRuntime runtime, Entity target) {
        if (!runtime.bindings().clear(target)) {
            return CommandFeedback.error(describe(target) + " is not bound to an NPC");
        }
        notifyChanged(runtime, target, null);
        return unbound(runtime, target, "Unbound " + describe(target));
    }

    private static CommandFeedback unbound(TalkboxRuntime runtime, Entity target, String message) {
        NpcProtection.clear(target);
        if (AutoBinder.match(runtime.autoBinds(), target).isEmpty()) {
            return CommandFeedback.ok(message);
        }
        target.addTag(AutoBinds.NO_AUTO_BIND_TAG);
        return new CommandFeedback(true, List.of(message, "It matches an auto_bind, so it now has the tag " + AutoBinds.NO_AUTO_BIND_TAG
                + " to stay unbound"));
    }

    public static Optional<String> unknownWarning(TalkboxRuntime runtime, TbId npc) {
        Collection<TbId> known = runtime.hooks().knownIds(ContentCategories.NPC);
        if (known.isEmpty() || known.contains(npc)) {
            return Optional.empty();
        }
        return Optional.of("Warning: no NPC definition " + npc + " is loaded");
    }

    public static String describe(Entity entity) {
        return entity.getDisplayName().getString() + " (" + BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()) + ")";
    }

    private static CommandFeedback inspect(TalkboxRuntime runtime, LivingEntity target, Optional<TbId> preset) {
        List<String> lines = new ArrayList<>();
        lines.add("Entity: " + describe(target));
        lines.add("UUID: " + target.getStringUUID());
        lines.add("Bound NPC: " + runtime.bindings().get(target).map(TbId::toString).orElse("none"));
        lines.add("Wand preset: " + preset.map(TbId::toString).orElse("none"));
        return new CommandFeedback(true, lines);
    }

    private static void notifyChanged(TalkboxRuntime runtime, Entity target, TbId npc) {
        String handle = target.getStringUUID();
        runtime.safely("onEntityBindingChanged", hooks -> hooks.onEntityBindingChanged(handle, npc));
    }

    private static boolean checkPermission(TalkboxRuntime runtime, ServerPlayer player) {
        if (TalkboxPermissions.has(player, TalkboxPermission.WAND)) {
            return true;
        }
        Feedback.send(player, CommandFeedback.error("You need permission level " + TalkboxPermission.WAND.defaultLevel(runtime.config())
                + " or the permission " + TalkboxPermission.WAND.node() + " to use the Talkbox Wand"));
        return false;
    }
}
