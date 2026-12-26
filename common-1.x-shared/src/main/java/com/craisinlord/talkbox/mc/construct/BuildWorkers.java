package com.craisinlord.talkbox.mc.construct;

import com.craisinlord.talkbox.core.construct.BuildCrew;
import com.craisinlord.talkbox.core.construct.BuildStage;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

final class BuildWorkers {
    private static final int HIRE_TICKS = 40;
    private static final int START_TICKS = 60;
    private static final int TICKS_PER_BLOCK = 14;
    private static final int PICK_UP_TICKS = 15;
    private static final int WORK_TICKS = 45;
    private static final int SWING_TICKS = 8;
    private static final int SHOW_TICKS = 40;
    private static final int MAX_HEIGHT_GAP = 12;
    private static final int SUPPLY_DISTANCE = 6;
    private static final double CLOSE = 2.2;
    private static final double VILLAGER_SPEED = 0.6;

    private enum Phase { TO_SUPPLY, PICK_UP, TO_SITE, WORK }

    private static final class Worker {
        private final UUID id;
        private final NpcHandle npc;
        private final int place;
        private Phase phase = Phase.TO_SUPPLY;
        private int ticks;
        private int patience;
        private BlockPos goal;
        private ItemStack load = ItemStack.EMPTY;

        private Worker(UUID id, NpcHandle npc, int place) {
            this.id = id;
            this.npc = npc;
            this.place = place;
        }
    }

    private final McServerPlatform platform;
    private final BuildStage.Foreman foreman;
    private final BuildCrew crew;
    private final BoundingBox site;
    private final Set<UUID> busy;
    private final List<Worker> workers = new ArrayList<>();
    private int ticks;

    BuildWorkers(McServerPlatform platform, BuildStage.Foreman foreman, BuildCrew crew, BoundingBox site, Set<UUID> busy) {
        this.platform = platform;
        this.foreman = foreman;
        this.crew = crew;
        this.site = site;
        this.busy = busy;
    }

    void tick(ServerLevel level, BlockPlan.Step next) {
        if (ticks++ % HIRE_TICKS == 0 && workers.size() < crew.count()) {
            hire(level);
        }
        Iterator<Worker> all = workers.iterator();
        while (all.hasNext()) {
            Worker worker = all.next();
            if (!(level.getEntity(worker.id) instanceof Mob mob) || !mob.isAlive() || mob.isSleeping()) {
                dismiss(level, worker);
                all.remove();
            } else if (!platform.talkTracker().isTalking(mob) && !(mob instanceof Villager villager && villager.isTrading())) {
                work(level, worker, mob, next);
            }
        }
    }

    private void hire(ServerLevel level) {
        TalkboxRuntime runtime = platform.runtime();
        BlockPos middle = site.getCenter();
        AABB around = new AABB(middle).inflate(crew.radius());
        List<Mob> free = new ArrayList<>(level.getEntitiesOfClass(Mob.class, around, mob -> mob.isAlive() && !mob.isSleeping() && !mob.isBaby()
                && !mob.isPassenger() && !busy.contains(mob.getUUID()) && !platform.talkTracker().isTalking(mob) && suits(runtime, mob)));
        free.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(middle.getX(), middle.getY(), middle.getZ())));
        for (Mob mob : free) {
            if (workers.size() >= crew.count()) {
                return;
            }
            Worker worker = new Worker(mob.getUUID(), runtime.bindings().handle(mob).orElse(null), workers.size());
            workers.add(worker);
            busy.add(worker.id);
            enter(level, worker, mob, Phase.TO_SUPPLY, null);
        }
    }

    private boolean suits(TalkboxRuntime runtime, Mob mob) {
        Optional<NpcHandle> npc = runtime.bindings().handle(mob);
        return crew.npcs().isEmpty() ? mob instanceof Villager && npc.isEmpty() : npc.isPresent() && crew.npcs().contains(npc.get().npc());
    }

    private void work(ServerLevel level, Worker worker, Mob mob, BlockPlan.Step next) {
        worker.ticks++;
        if (!worker.load.isEmpty() && worker.ticks % SHOW_TICKS == 0) {
            show(level, mob, worker.load);
        }
        switch (worker.phase) {
            case TO_SUPPLY -> {
                if (arrived(worker, mob)) {
                    enter(level, worker, mob, Phase.PICK_UP, next);
                }
            }
            case PICK_UP -> {
                if (worker.ticks >= PICK_UP_TICKS) {
                    worker.load = item(next);
                    show(level, mob, worker.load);
                    enter(level, worker, mob, Phase.TO_SITE, next);
                }
            }
            case TO_SITE -> {
                if (arrived(worker, mob)) {
                    enter(level, worker, mob, Phase.WORK, next);
                }
            }
            case WORK -> {
                BlockPos at = next.pos();
                mob.getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
                if (worker.ticks % SWING_TICKS == 0) {
                    mob.swing(InteractionHand.MAIN_HAND);
                }
                if (worker.ticks >= WORK_TICKS) {
                    worker.load = ItemStack.EMPTY;
                    show(level, mob, mob.getMainHandItem());
                    enter(level, worker, mob, Phase.TO_SUPPLY, next);
                }
            }
        }
    }

    private static boolean arrived(Worker worker, Mob mob) {
        return worker.goal == null || worker.ticks >= worker.patience
                || mob.distanceToSqr(worker.goal.getX() + 0.5, worker.goal.getY(), worker.goal.getZ() + 0.5) <= CLOSE * CLOSE;
    }

    private void enter(ServerLevel level, Worker worker, Mob mob, Phase phase, BlockPlan.Step next) {
        worker.phase = phase;
        worker.ticks = 0;
        if (phase != Phase.TO_SUPPLY && phase != Phase.TO_SITE) {
            return;
        }
        worker.goal = phase == Phase.TO_SUPPLY ? supply(level, worker, mob) : beside(level, next.pos(), worker);
        if (worker.goal == null) {
            return;
        }
        worker.patience = START_TICKS + (int) (Math.sqrt(mob.blockPosition().distSqr(worker.goal)) * TICKS_PER_BLOCK);
        Vec3 target = new Vec3(worker.goal.getX() + 0.5, worker.goal.getY(), worker.goal.getZ() + 0.5);
        if (worker.npc != null) {
            foreman.walk(worker.npc, target);
        } else {
            platform.mobControl().moveTo(mob, target, VILLAGER_SPEED);
        }
    }

    private BlockPos supply(ServerLevel level, Worker worker, Mob mob) {
        BlockPos middle = site.getCenter();
        int along = worker.place * 2 - crew.count();
        BlockPos[] sides = {
            new BlockPos(middle.getX() + along, 0, site.maxZ() + SUPPLY_DISTANCE), new BlockPos(site.maxX() + SUPPLY_DISTANCE, 0, middle.getZ() + along),
            new BlockPos(middle.getX() + along, 0, site.minZ() - SUPPLY_DISTANCE), new BlockPos(site.minX() - SUPPLY_DISTANCE, 0, middle.getZ() + along)};
        BlockPos nearest = null;
        for (BlockPos side : sides) {
            BlockPos ground = ground(level, side.getX(), side.getZ());
            if (ground != null && (nearest == null || ground.distSqr(mob.blockPosition()) < nearest.distSqr(mob.blockPosition()))) {
                nearest = ground;
            }
        }
        return nearest;
    }

    private BlockPos beside(ServerLevel level, BlockPos block, Worker worker) {
        int shift = worker.place * 2 - crew.count();
        int west = block.getX() - site.minX();
        int east = site.maxX() - block.getX();
        int north = block.getZ() - site.minZ();
        int south = site.maxZ() - block.getZ();
        int nearest = Math.min(Math.min(west, east), Math.min(north, south));
        if (nearest == west || nearest == east) {
            return ground(level, nearest == west ? site.minX() - 1 : site.maxX() + 1, Mth.clamp(block.getZ() + shift, site.minZ(), site.maxZ()));
        }
        return ground(level, Mth.clamp(block.getX() + shift, site.minX(), site.maxX()), nearest == north ? site.minZ() - 1 : site.maxZ() + 1);
    }

    private BlockPos ground(ServerLevel level, int x, int z) {
        if (!level.isLoaded(new BlockPos(x, site.minY(), z))) {
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, y, z);
        boolean reachable = y >= site.minY() - MAX_HEIGHT_GAP && y <= site.minY() + MAX_HEIGHT_GAP;
        return reachable && level.getFluidState(pos.below()).isEmpty() ? pos : null;
    }

    private static ItemStack item(BlockPlan.Step next) {
        return new ItemStack(next.phase() == BlockPlan.Phase.FLUID ? next.state().getFluidState().getType().getBucket()
                : next.phase() == BlockPlan.Phase.CLEAR ? Items.IRON_SHOVEL : next.state().getBlock().asItem());
    }

    private static void show(ServerLevel level, Mob mob, ItemStack stack) {
        level.getChunkSource().broadcast(mob, new ClientboundSetEquipmentPacket(mob.getId(), List.of(Pair.of(EquipmentSlot.MAINHAND, stack.copy()))));
    }

    private void dismiss(ServerLevel level, Worker worker) {
        busy.remove(worker.id);
        if (level.getEntity(worker.id) instanceof Mob mob) {
            if (!worker.load.isEmpty()) {
                show(level, mob, mob.getMainHandItem());
            }
            platform.mobControl().release(mob);
        }
        if (worker.npc != null) {
            foreman.release(worker.npc);
        }
    }

    void dismissAll(ServerLevel level) {
        for (Worker worker : workers) {
            dismiss(level, worker);
        }
        workers.clear();
    }

    int working() {
        return workers.size();
    }
}
