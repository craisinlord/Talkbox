package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.Talkbox;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3dc;

final class Fleets {
    private static final double LEAD = 1.5;
    private static final double LOOK_AHEAD = 5;
    private static final double CATCH_UP = 1.5;
    private static final int SCAN = 20;
    private static final int SETTLE_TICKS = 600;
    private static final double LOST = 64;
    private static final double CLIMB_SLACK = 0.25;
    private static final double PACE_SLACK = 1.5;
    private static final double PACE_RANGE = 4.5;
    private static final int SOFT_START = 60;
    private static final double SLOWEST = 0.15;
    private static final int TICKET_RADIUS = 2;
    private static final int TICKET_CHECK = 200;
    private static final SubLevelLoadingTicketType<Unit> KEEP_LOADED = SubLevelLoadingTicketType.create(
            ResourceLocation.fromNamespaceAndPath(Talkbox.MOD_ID, "fleet"), Unit.CODEC);
    private static final TicketType<ChunkPos> NEARBY = TicketType.create("talkbox_fleet", Comparator.comparingLong(ChunkPos::toLong), 60);

    private final ShipPilots pilots;
    private final Predicate<UUID> leading;
    private final Map<String, Formation> formations = new HashMap<>();
    private int age;

    private static final class Slot {
        final UUID ship;
        final Vec3 offset;
        double clear = Double.NaN;
        int landsAt;

        Slot(UUID ship, Vec3 offset) {
            this.ship = ship;
            this.offset = offset;
        }
    }

    private static final class Formation {
        final ServerLevel level;
        final UUID leader;
        final List<Slot> slots;
        double speed;
        int age;
        int settling;

        Formation(ServerLevel level, UUID leader, List<Slot> slots) {
            this.level = level;
            this.leader = leader;
            this.slots = slots;
        }
    }

    Fleets(ShipPilots pilots, Predicate<UUID> leading) {
        this.pilots = pilots;
        this.leading = leading;
    }

    boolean following(UUID ship) {
        for (Formation formation : formations.values()) {
            for (Slot slot : formation.slots) {
                if (slot.ship.equals(ship)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean together(ServerLevel level, UUID one, UUID other) {
        String fleet = Moorings.data(level).fleets.get(one);
        return fleet != null && fleet.equals(Moorings.data(level).fleets.get(other));
    }

    void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            Map<String, List<UUID>> fleets = new LinkedHashMap<>();
            Moorings.data(level).fleets.forEach((ship, fleet) -> fleets.computeIfAbsent(fleet, key -> new ArrayList<>()).add(ship));
            for (Map.Entry<String, List<UUID>> fleet : fleets.entrySet()) {
                steer(level, fleet.getKey(), fleet.getValue());
            }
        }
        if (++age % TICKET_CHECK == 0) {
            Set<UUID> flying = new HashSet<>();
            for (Formation formation : formations.values()) {
                flying.add(formation.leader);
                formation.slots.forEach(slot -> flying.add(slot.ship));
            }
            ShipTickets.keepOnly(server, KEEP_LOADED, flying);
        }
    }

    private void steer(ServerLevel level, String name, List<UUID> members) {
        UUID leader = null;
        for (UUID member : members) {
            if (leading.test(member)) {
                leader = member;
                break;
            }
        }
        Formation formation = formations.get(name);
        if (leader == null) {
            if (formation == null) {
                return;
            }
            if (formation.settling++ > SETTLE_TICKS || settled(formation)) {
                disband(name, formation);
                return;
            }
            leader = formation.leader;
        }
        Optional<ServerSubLevel> head = ShipIndex.byId(level, leader);
        if (head.isEmpty()) {
            if (formation != null) {
                disband(name, formation);
            }
            return;
        }
        if (formation == null || !formation.leader.equals(leader)) {
            if (formation != null) {
                disband(name, formation);
            }
            formation = capture(level, head.get(), members);
            formations.put(name, formation);
            hold(level, members, true);
        }
        if (leading.test(leader)) {
            formation.settling = 0;
            formation.speed = pilots.speed(leader) * CATCH_UP;
        }
        Vec3 at = ShipIndex.position(head.get());
        Vec3 velocity = formation.settling > 0 ? Vec3.ZERO : velocity(head.get());
        boolean scan = formation.age++ % SCAN == 0;
        double speed = formation.speed;
        double lag = 0;
        for (Slot slot : formation.slots) {
            if (leading.test(slot.ship)) {
                continue;
            }
            Optional<ServerSubLevel> ship = ShipIndex.byId(level, slot.ship);
            if (ship.isEmpty() || formation.age < slot.landsAt) {
                continue;
            }
            if (scan) {
                nearby(level, ship.get());
            }
            Vec3 off = ShipIndex.position(ship.get()).subtract(at.add(slot.offset));
            if (Double.isNaN(slot.clear)) {
                lag = Math.max(lag, Math.hypot(off.x, off.z));
            }
            if (follow(level, ship.get(), slot, at, velocity, speed, scan)) {
                slot.landsAt = formation.age + VoyageRunner.SETTLE;
            }
        }
        if (scan) {
            nearby(level, head.get());
        }
        if (formation.settling == 0) {
            double share = Math.max(SLOWEST, Math.min(Math.min(1, (double) formation.age / SOFT_START), 1 - (lag - PACE_SLACK) / PACE_RANGE));
            pilots.pace(leader, share >= 1 ? Double.POSITIVE_INFINITY : speed / CATCH_UP * share);
        }
    }

    private boolean follow(ServerLevel level, ServerSubLevel ship, Slot slot, Vec3 leader, Vec3 velocity, double speed, boolean scan) {
        Vec3 place = leader.add(slot.offset);
        Vec3 now = ShipIndex.position(ship);
        if (now.distanceTo(place) > LOST) {
            VoyageRunner.relocate(level, ship, place);
            return true;
        }
        if (scan) {
            double keel = ShipPilots.keel(ship);
            double wanted = place.y - keel - ShipPilots.CLEARANCE;
            double bottom = ShipPilots.clearBottom(level, ship, place.add(velocity.scale(LOOK_AHEAD)), wanted, wanted);
            slot.clear = Double.isNaN(bottom) ? Double.NaN : bottom + keel;
        }
        Vec3 aim = place.add(velocity.scale(LEAD));
        if (!Double.isNaN(slot.clear) && slot.clear > aim.y) {
            aim = now.y < slot.clear - CLIMB_SLACK ? new Vec3(now.x, slot.clear, now.z) : new Vec3(aim.x, slot.clear, aim.z);
        }
        pilots.escort(level, ship, aim, Math.max(speed, 1));
        return false;
    }

    private boolean settled(Formation formation) {
        for (Slot slot : formation.slots) {
            if (!pilots.escortArrived(slot.ship)) {
                return false;
            }
        }
        return true;
    }

    private void disband(String name, Formation formation) {
        List<UUID> members = new ArrayList<>();
        members.add(formation.leader);
        for (Slot slot : formation.slots) {
            pilots.dismiss(slot.ship);
            members.add(slot.ship);
        }
        pilots.pace(formation.leader, Double.POSITIVE_INFINITY);
        hold(formation.level, members, false);
        formations.remove(name);
    }

    private static void hold(ServerLevel level, List<UUID> members, boolean loaded) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        for (UUID member : members) {
            ShipIndex.byId(level, member).ifPresent(ship -> {
                if (loaded) {
                    container.addForceLoadTicket(ship, KEEP_LOADED, Unit.INSTANCE);
                } else {
                    container.removeForceLoadTicket(ship, KEEP_LOADED, Unit.INSTANCE);
                }
            });
        }
    }

    private static void nearby(ServerLevel level, ServerSubLevel ship) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(ShipIndex.position(ship)));
        level.getChunkSource().addRegionTicket(NEARBY, chunk, TICKET_RADIUS, chunk);
    }

    private static Formation capture(ServerLevel level, ServerSubLevel leader, List<UUID> members) {
        Vec3 origin = ShipIndex.position(leader);
        List<Slot> slots = new ArrayList<>();
        for (UUID member : members) {
            if (member.equals(leader.getUniqueId())) {
                continue;
            }
            ShipIndex.byId(level, member).ifPresent(ship -> slots.add(new Slot(member, ShipIndex.position(ship).subtract(origin))));
        }
        return new Formation(level, leader.getUniqueId(), slots);
    }

    private static Vec3 velocity(ServerSubLevel ship) {
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid()) {
            return Vec3.ZERO;
        }
        Vector3dc moving = handle.getLinearVelocity();
        return new Vec3(moving.x(), moving.y(), moving.z());
    }

    void clear() {
        age = 0;
        formations.values().forEach(formation -> pilots.pace(formation.leader, Double.POSITIVE_INFINITY));
        formations.clear();
    }
}
