package com.craisinlord.talkbox.compat.sable;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

final class Moorings {
    private static final String FILE = "talkbox_moorings";
    private static final String SHIPS = "ships";
    private static final String ASSEMBLED = "assembled";
    private static final String FLEETS = "fleets";
    private static final String SHIP = "ship";
    private static final String FLEET = "fleet";
    private static final double WAKE = 0.05;

    private final Map<UUID, Vec3> anchors = new HashMap<>();
    private final Predicate<UUID> busy;

    Moorings(Predicate<UUID> busy) {
        this.busy = busy;
    }

    static final class Data extends SavedData {
        final Set<UUID> ships = new LinkedHashSet<>();
        final Set<String> assembled = new LinkedHashSet<>();
        final Map<UUID, String> fleets = new LinkedHashMap<>();

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            for (Tag entry : tag.getList(SHIPS, Tag.TAG_INT_ARRAY)) {
                data.ships.add(NbtUtils.loadUUID(entry));
            }
            for (Tag entry : tag.getList(ASSEMBLED, Tag.TAG_STRING)) {
                data.assembled.add(entry.getAsString());
            }
            for (Tag entry : tag.getList(FLEETS, Tag.TAG_COMPOUND)) {
                CompoundTag member = (CompoundTag) entry;
                if (member.hasUUID(SHIP)) {
                    data.fleets.put(member.getUUID(SHIP), member.getString(FLEET));
                }
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (UUID ship : ships) {
                list.add(NbtUtils.createUUID(ship));
            }
            tag.put(SHIPS, list);
            ListTag done = new ListTag();
            for (String key : assembled) {
                done.add(StringTag.valueOf(key));
            }
            tag.put(ASSEMBLED, done);
            ListTag fleet = new ListTag();
            fleets.forEach((ship, name) -> {
                CompoundTag member = new CompoundTag();
                member.putUUID(SHIP, ship);
                member.putString(FLEET, name);
                fleet.add(member);
            });
            tag.put(FLEETS, fleet);
            return tag;
        }
    }

    static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), FILE);
    }

    void moor(ServerLevel level, ServerSubLevel ship) {
        Data data = data(level);
        if (data.ships.add(ship.getUniqueId())) {
            data.setDirty();
        }
        anchors.put(ship.getUniqueId(), ShipIndex.position(ship));
    }

    boolean unmoor(ServerLevel level, ServerSubLevel ship) {
        anchors.remove(ship.getUniqueId());
        Data data = data(level);
        boolean removed = data.ships.remove(ship.getUniqueId());
        if (removed) {
            data.setDirty();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle != null && handle.isValid()) {
                handle.addLinearAndAngularVelocity(new Vector3d(0, -WAKE, 0), new Vector3d());
            }
        }
        return removed;
    }

    boolean moored(ServerLevel level, UUID ship) {
        return data(level).ships.contains(ship);
    }

    void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            Set<UUID> ships = data(level).ships;
            for (UUID id : ships) {
                Optional<ServerSubLevel> found = ShipIndex.byId(level, id);
                if (found.isEmpty()) {
                    anchors.remove(id);
                    continue;
                }
                if (busy.test(id)) {
                    anchors.remove(id);
                    continue;
                }
                ServerSubLevel ship = found.get();
                Vec3 at = anchors.computeIfAbsent(id, key -> ShipIndex.position(ship));
                VoyageRunner.still(ship, at);
            }
        }
    }

    void clear() {
        anchors.clear();
    }
}
