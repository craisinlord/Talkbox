package com.craisinlord.talkbox.compat.sable;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class Overboard {
    static final TagKey<EntityType<?>> RESIDENTS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("talkbox", "ship_residents"));
    private static final int INTERVAL = 5;
    private static final double SIDE = 12;
    private static final double BELOW = 3;
    private static final double DEPTH = 96;
    private static final int WIDE_ENOUGH = 6;
    private static final int REPEAT_TICKS = 1200;
    private static final int INWARD = 3;

    private final Map<UUID, Fall> falls = new HashMap<>();
    private int age;

    private record Fall(int times, int at) {
    }

    void tick(MinecraftServer server) {
        if (age++ % INTERVAL != 0) {
            return;
        }
        falls.values().removeIf(fall -> age - fall.at() > REPEAT_TICKS);
        for (ServerLevel level : server.getAllLevels()) {
            Moorings.Data data = Moorings.data(level);
            Set<UUID> ships = new LinkedHashSet<>(data.ships);
            ships.addAll(data.fleets.keySet());
            for (UUID id : ships) {
                ShipIndex.byId(level, id).ifPresent(ship -> rescue(level, ship));
            }
        }
    }

    private void rescue(ServerLevel level, ServerSubLevel ship) {
        AABB plot = ShipIndex.plotBox(ship);
        AABB under = new AABB(plot.minX - SIDE, plot.minY - DEPTH, plot.minZ - SIDE, plot.maxX + SIDE, plot.minY - BELOW, plot.maxZ + SIDE);
        for (LivingEntity fallen : level.getEntitiesOfClass(LivingEntity.class, under, entity -> entity.getType().is(RESIDENTS) && !entity.isPassenger())) {
            Fall before = falls.get(fallen.getUUID());
            int times = before == null ? 0 : before.times() + 1;
            deck(level, plot, fallen.position(), times * INWARD).ifPresent(at -> {
                falls.put(fallen.getUUID(), new Fall(times, age));
                fallen.teleportTo(at.x, at.y, at.z);
                fallen.setDeltaMovement(Vec3.ZERO);
                fallen.resetFallDistance();
            });
        }
    }

    private static Optional<Vec3> deck(ServerLevel level, AABB plot, Vec3 near, int inward) {
        int x = (int) Math.floor(Math.max(plot.minX, Math.min(plot.maxX - 1, near.x)));
        int z = (int) Math.floor(Math.max(plot.minZ, Math.min(plot.maxZ - 1, near.z)));
        int cx = (int) Math.floor(plot.getCenter().x);
        int cz = (int) Math.floor(plot.getCenter().z);
        int steps = Math.max(Math.abs(cx - x), Math.abs(cz - z));
        BlockPos open = null;
        BlockPos narrow = null;
        for (int step = Math.min(inward, steps); step <= steps; step++) {
            double f = steps == 0 ? 0 : (double) step / steps;
            int atX = (int) Math.round(x + (cx - x) * f);
            int atZ = (int) Math.round(z + (cz - z) * f);
            for (int y = (int) Math.floor(plot.minY); y <= (int) Math.floor(plot.maxY); y++) {
                BlockPos floor = new BlockPos(atX, y, atZ);
                if (!standable(level, floor)) {
                    continue;
                }
                if (!wide(level, floor)) {
                    narrow = narrow == null ? floor : narrow;
                } else if (covered(level, plot, floor)) {
                    return Optional.of(Vec3.atBottomCenterOf(floor.above()));
                } else {
                    open = open == null ? floor : open;
                }
            }
        }
        return Optional.ofNullable(open != null ? open : narrow).map(floor -> Vec3.atBottomCenterOf(floor.above()));
    }

    private static boolean standable(ServerLevel level, BlockPos floor) {
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP) && clear(level, floor.above()) && clear(level, floor.above(2));
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    private static boolean wide(ServerLevel level, BlockPos floor) {
        int around = 0;
        for (BlockPos beside : BlockPos.betweenClosed(floor.offset(-1, 0, -1), floor.offset(1, 0, 1))) {
            if (standable(level, beside)) {
                around++;
            }
        }
        return around >= WIDE_ENOUGH;
    }

    private static boolean covered(ServerLevel level, AABB plot, BlockPos floor) {
        for (int y = floor.getY() + 3; y <= (int) Math.floor(plot.maxY); y++) {
            BlockPos above = new BlockPos(floor.getX(), y, floor.getZ());
            if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
