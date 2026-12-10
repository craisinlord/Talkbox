package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.sequence.Vec3;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

final class SableShipFrames implements ShipFrames.Frames {
    @Override
    public Optional<Vec3> resolve(TbId dimension, String ship, Vec3 offset) {
        for (ServerLevel level : levels(dimension)) {
            Optional<Vec3> found = ShipIndex.named(level, ship).map(sub -> core(ShipIndex.toWorld(sub, mc(offset))));
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<PlaceRef.Point> anchor(TbId dimension, Vec3 pos) {
        net.minecraft.world.phys.Vec3 at = mc(pos);
        for (ServerLevel level : levels(dimension)) {
            Optional<PlaceRef.Point> found = ShipIndex.at(level, at)
                    .map(ship -> new PlaceRef.Point(core(ShipIndex.toLocal(ship, at, level)), dimension, ShipIndex.name(ship)));
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> carrying(UUID entity) {
        return entity(entity).flatMap(ShipIndex::carrying).map(ShipIndex::name);
    }

    @Override
    public OptionalDouble distance(String ship, UUID entity) {
        Optional<Entity> found = entity(entity);
        if (found.isEmpty() || !(found.get().level() instanceof ServerLevel level)) {
            return OptionalDouble.empty();
        }
        Optional<ServerSubLevel> sub = ShipIndex.named(level, ship);
        if (sub.isEmpty()) {
            return OptionalDouble.empty();
        }
        AABB box = ShipIndex.worldBox(sub.get());
        net.minecraft.world.phys.Vec3 at = found.get().position();
        double dx = Math.max(0, Math.max(box.minX - at.x, at.x - box.maxX));
        double dy = Math.max(0, Math.max(box.minY - at.y, at.y - box.maxY));
        double dz = Math.max(0, Math.max(box.minZ - at.z, at.z - box.maxZ));
        return OptionalDouble.of(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    @Override
    public OptionalDouble speed(TbId dimension, String ship) {
        for (ServerLevel level : levels(dimension)) {
            Optional<ServerSubLevel> found = ShipIndex.named(level, ship);
            if (found.isPresent()) {
                RigidBodyHandle handle = RigidBodyHandle.of(found.get());
                return handle == null || !handle.isValid() ? OptionalDouble.of(0) : OptionalDouble.of(handle.getLinearVelocity().length());
            }
        }
        return OptionalDouble.empty();
    }

    private static Optional<Entity> entity(UUID id) {
        for (ServerLevel level : levels(null)) {
            Entity found = level.getEntity(id);
            if (found != null) {
                return Optional.of(found);
            }
        }
        return Optional.empty();
    }

    static List<ServerLevel> levels(TbId dimension) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        List<ServerLevel> levels = new ArrayList<>();
        if (server == null) {
            return levels;
        }
        if (dimension == null) {
            server.getAllLevels().forEach(levels::add);
            return levels;
        }
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(dimension.namespace(), dimension.path())));
        if (level != null) {
            levels.add(level);
        }
        return levels;
    }

    static net.minecraft.world.phys.Vec3 mc(Vec3 pos) {
        return new net.minecraft.world.phys.Vec3(pos.x(), pos.y(), pos.z());
    }

    static Vec3 core(net.minecraft.world.phys.Vec3 pos) {
        return new Vec3(pos.x, pos.y, pos.z);
    }
}
