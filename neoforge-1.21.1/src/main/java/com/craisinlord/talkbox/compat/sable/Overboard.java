package com.craisinlord.talkbox.compat.sable;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class Overboard {
    static final TagKey<EntityType<?>> RESIDENTS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("talkbox", "ship_residents"));
    private static final int INTERVAL = 5;
    private static final double SIDE = 12;
    private static final double BELOW = 3;
    private static final double DEPTH = 96;

    private int age;

    void tick(MinecraftServer server) {
        if (age++ % INTERVAL != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Moorings.Data data = Moorings.data(level);
            Set<UUID> ships = new LinkedHashSet<>(data.ships);
            ships.addAll(data.fleets.keySet());
            for (UUID id : ships) {
                ShipIndex.byId(level, id).ifPresent(ship -> rescue(level, ship));
            }
        }
    }

    private static void rescue(ServerLevel level, ServerSubLevel ship) {
        AABB plot = ShipIndex.plotBox(ship);
        AABB under = new AABB(plot.minX - SIDE, plot.minY - DEPTH, plot.minZ - SIDE, plot.maxX + SIDE, plot.minY - BELOW, plot.maxZ + SIDE);
        for (LivingEntity fallen : level.getEntitiesOfClass(LivingEntity.class, under, entity -> entity.getType().is(RESIDENTS) && !entity.isPassenger())) {
            deck(level, plot, fallen.position()).ifPresent(at -> {
                fallen.teleportTo(at.x, at.y, at.z);
                fallen.setDeltaMovement(Vec3.ZERO);
                fallen.resetFallDistance();
            });
        }
    }

    private static Optional<Vec3> deck(ServerLevel level, AABB plot, Vec3 near) {
        int x = (int) Math.floor(Math.max(plot.minX, Math.min(plot.maxX - 1, near.x)));
        int z = (int) Math.floor(Math.max(plot.minZ, Math.min(plot.maxZ - 1, near.z)));
        int cx = (int) Math.floor(plot.getCenter().x);
        int cz = (int) Math.floor(plot.getCenter().z);
        int steps = Math.max(Math.abs(cx - x), Math.abs(cz - z));
        for (int step = 0; step <= steps; step++) {
            double f = steps == 0 ? 0 : (double) step / steps;
            Optional<Vec3> found = column(level, plot, (int) Math.round(x + (cx - x) * f), (int) Math.round(z + (cz - z) * f));
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static Optional<Vec3> column(ServerLevel level, AABB plot, int x, int z) {
        for (int y = (int) Math.floor(plot.maxY); y >= (int) Math.floor(plot.minY); y--) {
            BlockPos floor = new BlockPos(x, y, z);
            if (level.getBlockState(floor).blocksMotion() && level.getBlockState(floor.above()).isAir() && level.getBlockState(floor.above(2)).isAir()) {
                return Optional.of(Vec3.atBottomCenterOf(floor.above()));
            }
        }
        return Optional.empty();
    }
}
