package com.craisinlord.talkbox.mc.interact;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.trigger.server.ItemUse;
import com.craisinlord.talkbox.core.trigger.server.ItemUseResult;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.mc.binding.BlockHandles;
import com.craisinlord.talkbox.mc.item.ItemDialogueData;
import com.craisinlord.talkbox.mc.item.TalkboxWandItem;
import com.craisinlord.talkbox.mc.quest.QuestEvents;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public final class InteractionHandler {
    private InteractionHandler() {}

    public static InteractionResult onEntityInteract(Player player, Level level, InteractionHand hand, Entity target) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || !Talkbox.isInitialized()) {
            return InteractionResult.PASS;
        }
        if (!(target instanceof LivingEntity living) || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        TalkboxRuntime runtime = Talkbox.runtime();
        Optional<ItemStack> wand = wand(player, hand);
        if (wand.isPresent()) {
            return WandActions.useOnEntity(runtime, serverPlayer, wand.get(), living);
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return blocked(runtime, serverPlayer) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        Optional<NpcHandle> handle = runtime.bindings().handle(living);
        if (handle.isEmpty()) {
            return InteractionResult.PASS;
        }
        return interact(runtime, serverPlayer, handle.get());
    }

    public static InteractionResult onBlockInteract(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || !Talkbox.isInitialized()) {
            return InteractionResult.PASS;
        }
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }
        TalkboxRuntime runtime = Talkbox.runtime();
        BlockPos pos = hit.getBlockPos();
        Optional<ItemStack> wand = wand(player, hand);
        if (wand.isPresent()) {
            return WandActions.useOnBlock(runtime, serverPlayer, wand.get(), level, pos);
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return blocked(runtime, serverPlayer) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        String blockHandle = BlockHandles.of(level, pos);
        Optional<TbId> npc = runtime.hooks().blockBinding(blockHandle);
        QuestEvents.blockInteracted(serverPlayer, level.getBlockState(pos), npc.orElse(null));
        if (npc.isEmpty() || player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        return interact(runtime, serverPlayer, NpcHandle.block(npc.get(), blockHandle));
    }

    public static boolean onItemUse(Player player, Level level, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer) || !Talkbox.isInitialized() || player.isSpectator()) {
            return false;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            return false;
        }
        if (TalkboxWandItem.isWand(stack)) {
            WandActions.useInAir(Talkbox.runtime(), serverPlayer, stack);
            return true;
        }
        if (blocked(Talkbox.runtime(), serverPlayer)) {
            serverPlayer.inventoryMenu.sendAllDataToRemote();
            return true;
        }
        ItemUse use = new ItemUse(WorldEvents.itemId(stack), WorldEvents.itemTags(stack), ItemDialogueData.read(stack).orElse(null),
                player.isShiftKeyDown());
        ItemUseResult result = Talkbox.runtime().itemUse(serverPlayer, use);
        if (!result.cancelVanilla()) {
            return false;
        }
        if (result.consume() > 0 && !player.getAbilities().instabuild) {
            stack.shrink(Math.min(result.consume(), stack.getCount()));
        }
        return true;
    }

    private static Optional<ItemStack> wand(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (TalkboxWandItem.isWand(held)) {
            return Optional.of(held);
        }
        ItemStack offhand = player.getOffhandItem();
        if (hand == InteractionHand.MAIN_HAND && TalkboxWandItem.isWand(offhand)) {
            return Optional.of(offhand);
        }
        return Optional.empty();
    }

    private static InteractionResult interact(TalkboxRuntime runtime, ServerPlayer player, NpcHandle handle) {
        UUID id = player.getUUID();
        boolean[] consumed = new boolean[1];
        runtime.safely("onInteract", hooks -> consumed[0] = hooks.onInteract(id, handle));
        if (!consumed[0]) {
            return InteractionResult.PASS;
        }
        runtime.server().ifPresent(server -> runtime.interactGuard().talked(id, server.getTickCount()));
        return InteractionResult.SUCCESS;
    }

    private static boolean blocked(TalkboxRuntime runtime, ServerPlayer player) {
        return runtime.server()
                .map(server -> runtime.interactGuard().blocks(player.getUUID(), server.getTickCount()))
                .orElse(false);
    }
}
