package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.server.BlockHandles;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.mc.interact.WorldEvents;
import com.craisinlord.talkbox.mc.quest.QuestEvents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;

public final class PlayerWatcher {
    public static final double NEARBY_RADIUS = 48.0;
    public static final int SCAN_INTERVAL_TICKS = 20;
    public static final int INVENTORY_INTERVAL_TICKS = 10;
    public static final double MOVE_THRESHOLD_SQR = 1.0;

    private final TalkboxRuntime runtime;
    private final Map<UUID, Watched> watched = new HashMap<>();
    private long ticks;

    public PlayerWatcher(TalkboxRuntime runtime) {
        this.runtime = runtime;
    }

    public void tick(List<ServerPlayer> players) {
        ticks++;
        for (ServerPlayer player : players) {
            Watched state = watched.computeIfAbsent(player.getUUID(), id -> new Watched());
            checkSleep(player, state);
            long phase = ticks + Math.floorMod(player.getUUID().hashCode(), SCAN_INTERVAL_TICKS);
            if (phase % INVENTORY_INTERVAL_TICKS == 0) {
                checkInventory(player, state);
            }
            if (phase % SCAN_INTERVAL_TICKS == 0) {
                checkMovement(player, state);
                UUID id = player.getUUID();
                List<NpcHandle> nearby = nearby(player);
                runtime.safely("onNearbyNpcs", hooks -> hooks.onNearbyNpcs(id, nearby));
            }
        }
    }

    public void tickPaused(List<ServerPlayer> players) {
        ticks++;
        for (ServerPlayer player : players) {
            player.containerMenu.broadcastChanges();
            if (ticks % INVENTORY_INTERVAL_TICKS == 0) {
                checkInventory(player, watched.computeIfAbsent(player.getUUID(), id -> new Watched()));
            }
        }
    }

    public void forget(UUID player) {
        watched.remove(player);
    }

    public void clear() {
        watched.clear();
        ticks = 0;
    }

    public List<NpcHandle> nearby(ServerPlayer player) {
        List<NpcHandle> handles = new ArrayList<>();
        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(NEARBY_RADIUS);
        for (Entity entity : level.getEntities((Entity) null, box, candidate -> candidate instanceof LivingEntity && candidate.isAlive()
                && !(candidate instanceof ServerPlayer))) {
            runtime.bindings().handle(entity).ifPresent(handles::add);
        }
        TbId dimension = McIds.fromLocation(level.dimension().location());
        runtime.hooks().blockBindingsNear(dimension, player.getX(), player.getY(), player.getZ(), NEARBY_RADIUS).forEach((location, npc) -> {
            BlockPos pos = new BlockPos(location.x(), location.y(), location.z());
            if (level.isLoaded(pos) && !level.getBlockState(pos).isAir()) {
                handles.add(NpcHandle.block(npc, BlockHandles.format(location)));
            }
        });
        return handles;
    }

    private static void checkSleep(ServerPlayer player, Watched state) {
        boolean sleeping = player.isSleeping();
        if (sleeping != state.sleeping) {
            state.sleeping = sleeping;
            WorldEvents.playerSlept(player, sleeping);
        }
    }

    private void checkMovement(ServerPlayer player, Watched state) {
        Vec3 position = player.position();
        boolean moved = state.position == null || state.dimension != player.level().dimension()
                || state.position.distanceToSqr(position) >= MOVE_THRESHOLD_SQR;
        if (!moved) {
            return;
        }
        state.position = position;
        state.dimension = player.level().dimension();
        QuestEvents.post(player, QuestEvents.movement(player));
    }

    private void checkInventory(ServerPlayer player, Watched state) {
        if (!runtime.hooks().watchesInventory(player.getUUID())) {
            state.inventoryKnown = false;
            return;
        }
        int hash = inventoryHash(player.getInventory());
        if (state.inventoryKnown && hash == state.inventoryHash) {
            return;
        }
        boolean first = !state.inventoryKnown;
        state.inventoryHash = hash;
        state.inventoryKnown = true;
        if (!first) {
            QuestEvents.post(player, QuestEvent.INVENTORY_CHANGED);
        }
    }

    private static int inventoryHash(Inventory inventory) {
        int hash = 1;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            hash = 31 * hash + (stack.isEmpty() ? 0 : stackHash(stack) * 31 + stack.getCount());
        }
        return hash;
    }

    private static int stackHash(ItemStack stack) {
        return 31 * Item.getId(stack.getItem()) + Objects.hashCode(stack.getTag());
    }

    private static final class Watched {
        private Vec3 position;
        private ResourceKey<Level> dimension;
        private int inventoryHash;
        private boolean inventoryKnown;
        private boolean sleeping;
    }
}
