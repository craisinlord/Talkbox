package com.craisinlord.talkbox.compat.sable;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ShipIndex {
    private static final double FEET_DEPTH = 1.5;

    private ShipIndex() {}

    static List<ServerSubLevel> ships(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        return container == null ? List.of() : container.getAllSubLevels();
    }

    static Optional<ServerSubLevel> byId(ServerLevel level, UUID id) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || id == null) {
            return Optional.empty();
        }
        SubLevel found = container.getSubLevel(id);
        return found instanceof ServerSubLevel server && !server.isRemoved() ? Optional.of(server) : Optional.empty();
    }

    static Optional<ServerSubLevel> named(ServerLevel level, String name) {
        if (name == null) {
            return Optional.empty();
        }
        for (ServerSubLevel ship : ships(level)) {
            if (!ship.isRemoved() && (name.equalsIgnoreCase(ship.getName()) || name.equalsIgnoreCase(ship.getUniqueId().toString()))) {
                return Optional.of(ship);
            }
        }
        return Optional.empty();
    }

    static Optional<ServerSubLevel> carrying(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return Optional.empty();
        }
        Entity body = entity.getVehicle() != null ? entity.getVehicle() : entity;
        return at(level, body.position());
    }

    static Optional<ServerSubLevel> at(ServerLevel level, Vec3 pos) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return Optional.empty();
        }
        BlockPos block = BlockPos.containing(pos);
        if (container.inBounds(block)) {
            LevelPlot plot = container.getPlot(new ChunkPos(block));
            return plot != null && plot.getSubLevel() instanceof ServerSubLevel ship && !ship.isRemoved() ? Optional.of(ship) : Optional.empty();
        }
        for (ServerSubLevel ship : container.getAllSubLevels()) {
            if (ship.isRemoved()) {
                continue;
            }
            Vec3 local = ship.logicalPose().transformPositionInverse(pos);
            if (!ship.getPlot().contains(local)) {
                continue;
            }
            for (double down = 0; down <= FEET_DEPTH; down += 0.5) {
                if (!level.getBlockState(BlockPos.containing(local.x, local.y - down - 0.01, local.z)).isAir()) {
                    return Optional.of(ship);
                }
            }
        }
        return Optional.empty();
    }

    static Vec3 toLocal(SubLevel ship, Vec3 pos, ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        Vec3 plotPos = container != null && container.inBounds(BlockPos.containing(pos)) ? pos : ship.logicalPose().transformPositionInverse(pos);
        return plotPos.subtract(center(ship));
    }

    static Vec3 toWorld(SubLevel ship, Vec3 offset) {
        return ship.logicalPose().transformPosition(center(ship).add(offset));
    }

    static Vec3 plotToWorld(SubLevel ship, Vec3 plotPos) {
        return ship.logicalPose().transformPosition(plotPos);
    }

    static String name(SubLevel ship) {
        String name = ship.getName();
        return name == null || name.isBlank() ? ship.getUniqueId().toString() : name;
    }

    static AABB worldBox(SubLevel ship) {
        AABB plot = plotBox(ship);
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = ship.logicalPose().transformPosition(new Vec3((corner & 1) == 0 ? plot.minX : plot.maxX,
                    (corner & 2) == 0 ? plot.minY : plot.maxY, (corner & 4) == 0 ? plot.minZ : plot.maxZ));
            minX = Math.min(minX, at.x);
            minY = Math.min(minY, at.y);
            minZ = Math.min(minZ, at.z);
            maxX = Math.max(maxX, at.x);
            maxY = Math.max(maxY, at.y);
            maxZ = Math.max(maxZ, at.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    static AABB plotBox(SubLevel ship) {
        BoundingBox3ic box = ship.getPlot().getBoundingBox();
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
    }

    static Vec3 position(SubLevel ship) {
        return new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z());
    }

    private static Vec3 center(SubLevel ship) {
        return Vec3.atLowerCornerOf(ship.getPlot().getCenterBlock());
    }
}
