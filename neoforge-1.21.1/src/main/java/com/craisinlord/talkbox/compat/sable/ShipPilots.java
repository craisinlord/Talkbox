package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.core.ship.Autopilot;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class ShipPilots implements AbilityHooks.Ships {
    private static final double SEAT_SEARCH = 8.0;
    private static final double DAMPING = 0.25;
    private static final double LEVELING = 3.0;
    private static final double TURN_RATE = 0.8;
    private static final int CONTROL_REFRESH = 100;
    private static final double NEIGHBOUR_GAP = 6.0;
    static final double CLEARANCE = 3.0;
    static final double ESCORT_SPEED = 8.0;
    private static final int GROUND_STEP = 2;

    private final Map<UUID, Pilot> pilots = new ConcurrentHashMap<>();
    private final BiFunction<ServerLevel, ServerSubLevel, ShipControls> controlFinder;
    private Moorings moorings = new Moorings(this::flying);

    ShipPilots(BiFunction<ServerLevel, ServerSubLevel, ShipControls> controlFinder) {
        this.controlFinder = controlFinder;
    }

    private static final class Pilot {
        final ServerLevel level;
        final UUID entity;
        final UUID ship;
        final Autopilot autopilot;
        final double keel;
        ShipControls controls;
        Autopilot climb;
        double climbTo;
        int age;
        boolean arrived;

        Pilot(ServerLevel level, UUID entity, UUID ship, Autopilot autopilot, double keel) {
            this.level = level;
            this.entity = entity;
            this.ship = ship;
            this.autopilot = autopilot;
            this.keel = keel;
        }
    }

    @Override
    public boolean pilot(LivingEntity npc, Vec3 target, PilotOrder order, boolean instant) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return false;
        }
        Optional<ServerSubLevel> found = order.ship() != null ? ShipIndex.named(level, order.ship()) : ShipIndex.carrying(npc);
        if (found.isEmpty()) {
            return false;
        }
        ServerSubLevel ship = found.get();
        release(npc);
        releaseShip(ship.getUniqueId());
        double keel = keel(ship);
        Vec3 aim = target.add(0, keel, 0);
        if (instant) {
            VoyageRunner.relocate(level, ship, aim);
            return true;
        }
        double clear = clearBottom(level, ship, target);
        PilotOrder course = order;
        if (!Double.isNaN(clear)) {
            double cruise = clear + keel;
            if (!course.hasAltitude() || course.altitude() < cruise) {
                course = new PilotOrder(order.ship(), order.speed(), order.assist(), cruise, order.land());
            }
        }
        Pilot pilot = new Pilot(level, npc.getUUID(), ship.getUniqueId(), new Autopilot(course, SableShipFrames.core(aim)), keel);
        if (!Double.isNaN(clear)) {
            Vec3 now = ShipIndex.position(ship);
            pilot.climbTo = clear + keel;
            pilot.climb = new Autopilot(new PilotOrder(order.ship(), order.speed(), order.assist(), Double.NaN, false),
                    SableShipFrames.core(new Vec3(now.x, pilot.climbTo, now.z)));
        }
        pilot.controls = controls(level, ship);
        if (pilot.controls != null) {
            pilot.controls.take(level);
        }
        board(npc, ship, pilot.controls);
        pilots.put(npc.getUUID(), pilot);
        ShipEvents.announce(level, Optional.of(npc), ShipIndex.position(ship), ShipEvents.SHIP_DEPARTED);
        return true;
    }

    @Override
    public Optional<Boolean> arrived(Entity entity, Vec3 target) {
        Pilot pilot = pilots.get(entity.getUUID());
        return pilot == null ? Optional.empty() : Optional.of(pilot.autopilot.arrived());
    }

    @Override
    public boolean release(Entity entity) {
        Pilot pilot = pilots.remove(entity.getUUID());
        if (pilot == null) {
            return false;
        }
        if (pilot.controls != null) {
            pilot.controls.letGo(pilot.level);
        }
        return true;
    }

    @Override
    public boolean piloting(Entity entity) {
        return pilots.containsKey(entity.getUUID());
    }

    @Override
    public List<String> describe(ServerLevel level, Vec3 at) {
        Optional<ServerSubLevel> found = ShipIndex.at(level, at);
        if (found.isEmpty()) {
            return List.of();
        }
        ServerSubLevel ship = found.get();
        Vec3 local = ShipIndex.toLocal(ship, at, level);
        List<String> lines = new ArrayList<>();
        lines.add("Ship: " + ShipIndex.name(ship) + (ship.getName() == null || ship.getName().isBlank() ? " (no name yet: /talkbox ship name <name>)" : ""));
        lines.add(String.format(java.util.Locale.ROOT, "Here: {\"ship\": \"%s\", \"pos\": [%.1f, %.1f, %.1f]}", ShipIndex.name(ship), local.x, local.y, local.z));
        ShipControls controls = controls(level, ship);
        if (controls != null) {
            lines.add("Controls: " + controls.wheelCount() + " steering wheel(s), " + controls.throttleCount() + " throttle lever(s)");
        }
        long flown = pilots.values().stream().filter(pilot -> pilot.ship.equals(ship.getUniqueId())).count();
        if (flown > 0) {
            lines.add("Flown by a Talkbox NPC");
        }
        if (moorings.moored(level, ship.getUniqueId())) {
            lines.add("Moored: holds still unless a Talkbox NPC flies it (/talkbox ship unmoor)");
        }
        return lines;
    }

    @Override
    public boolean rename(ServerLevel level, Vec3 at, String name) {
        Optional<ServerSubLevel> found = ShipIndex.at(level, at);
        found.ifPresent(ship -> ship.setName(name));
        return found.isPresent();
    }

    @Override
    public AbilityHooks.Assembly assemble(ServerLevel level, StructurePiece piece, String name) {
        return ShipAssembly.assemble(level, piece, name, moorings);
    }

    @Override
    public boolean moor(ServerLevel level, Vec3 at, boolean moored) {
        Optional<ServerSubLevel> found = ShipIndex.at(level, at);
        if (found.isEmpty()) {
            return false;
        }
        if (moored) {
            moorings.moor(level, found.get());
        } else {
            moorings.unmoor(level, found.get());
        }
        return true;
    }

    void moorings(Moorings moorings) {
        this.moorings = moorings;
    }

    boolean flying(UUID ship) {
        return pilots.values().stream().anyMatch(pilot -> pilot.ship.equals(ship));
    }

    boolean captained(UUID ship) {
        return pilots.values().stream().anyMatch(pilot -> pilot.entity != null && pilot.ship.equals(ship));
    }

    double speed(UUID ship) {
        return pilots.values().stream().filter(pilot -> pilot.entity != null && pilot.ship.equals(ship))
                .mapToDouble(pilot -> pilot.autopilot.order().speed()).findFirst().orElse(ESCORT_SPEED);
    }

    void escort(ServerLevel level, ServerSubLevel ship, Vec3 aim, double speed) {
        com.craisinlord.talkbox.core.sequence.Vec3 target = SableShipFrames.core(aim);
        Pilot escort = pilots.get(ship.getUniqueId());
        if (escort != null && Math.abs(escort.autopilot.order().speed() - speed) < 0.5) {
            escort.autopilot.retarget(target);
            return;
        }
        Pilot fresh = new Pilot(level, null, ship.getUniqueId(), new Autopilot(new PilotOrder(ship.getName(), speed, 1, Double.NaN, false), target), keel(ship));
        pilots.put(ship.getUniqueId(), fresh);
    }

    void pace(UUID ship, double speed) {
        for (Pilot pilot : pilots.values()) {
            if (pilot.entity != null && pilot.ship.equals(ship)) {
                pilot.autopilot.cap(speed);
                if (pilot.climb != null) {
                    pilot.climb.cap(speed);
                }
            }
        }
    }

    boolean escortArrived(UUID ship) {
        Pilot escort = pilots.get(ship);
        return escort == null || escort.entity != null || escort.autopilot.arrived();
    }

    void dismiss(UUID ship) {
        Pilot escort = pilots.get(ship);
        if (escort != null && escort.entity == null) {
            pilots.remove(ship);
        }
    }

    void releaseShip(UUID ship) {
        pilots.entrySet().removeIf(entry -> {
            if (!entry.getValue().ship.equals(ship)) {
                return false;
            }
            if (entry.getValue().controls != null) {
                entry.getValue().controls.letGo(entry.getValue().level);
            }
            return true;
        });
    }

    void clear() {
        pilots.clear();
    }

    static double clearBottom(ServerLevel level, ServerSubLevel ship, Vec3 target) {
        double bottom = ShipIndex.worldBox(ship).minY;
        return clearBottom(level, ship, target, bottom - CLEARANCE, bottom);
    }

    static double clearBottom(ServerLevel level, ServerSubLevel ship, Vec3 target, double shipFloor, double groundFloor) {
        AABB hull = ShipIndex.worldBox(ship);
        Vec3 center = hull.getCenter();
        double dx = target.x - center.x;
        double dz = target.z - center.z;
        double halfX = hull.getXsize() / 2 + NEIGHBOUR_GAP;
        double halfZ = hull.getZsize() / 2 + NEIGHBOUR_GAP;
        double top = Double.NaN;
        for (ServerSubLevel other : ShipIndex.ships(level)) {
            if (other.getUniqueId().equals(ship.getUniqueId()) || other.isRemoved() || Fleets.together(level, ship.getUniqueId(), other.getUniqueId())) {
                continue;
            }
            AABB box = ShipIndex.worldBox(other);
            if (box.maxY > shipFloor && swept(center, dx, dz, box.minX - halfX, box.maxX + halfX, box.minZ - halfZ, box.maxZ + halfZ)) {
                top = Double.isNaN(top) ? box.maxY : Math.max(top, box.maxY);
            }
        }
        double ground = ground(level, hull, center, dx, dz, halfX, halfZ);
        if (ground > groundFloor) {
            top = Double.isNaN(top) ? ground : Math.max(top, ground);
        }
        return Double.isNaN(top) ? Double.NaN : top + CLEARANCE;
    }

    private static double ground(ServerLevel level, AABB hull, Vec3 center, double dx, double dz, double halfX, double halfZ) {
        double top = level.getMinBuildHeight();
        int minX = (int) Math.floor(Math.min(center.x, center.x + dx) - halfX);
        int maxX = (int) Math.ceil(Math.max(center.x, center.x + dx) + halfX);
        int minZ = (int) Math.floor(Math.min(center.z, center.z + dz) - halfZ);
        int maxZ = (int) Math.ceil(Math.max(center.z, center.z + dz) + halfZ);
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            int west = chunkX << 4;
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                int north = chunkZ << 4;
                if (!swept(center, dx, dz, west - halfX, west + 15 + halfX, north - halfZ, north + 15 + halfZ)
                        || level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                    continue;
                }
                for (int x = firstStep(minX, west); x <= Math.min(maxX, west + 15); x += GROUND_STEP) {
                    for (int z = firstStep(minZ, north); z <= Math.min(maxZ, north + 15); z += GROUND_STEP) {
                        if (swept(center, dx, dz, x - halfX, x + halfX, z - halfZ, z + halfZ)) {
                            top = Math.max(top, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z));
                        }
                    }
                }
            }
        }
        return top;
    }

    private static int firstStep(int min, int edge) {
        return edge <= min ? min : edge + Math.floorMod(min - edge, GROUND_STEP);
    }

    private static boolean swept(Vec3 from, double dx, double dz, double minX, double maxX, double minZ, double maxZ) {
        double enter = 0;
        double leave = 1;
        double[] starts = {from.x, from.z};
        double[] moves = {dx, dz};
        double[] lows = {minX, minZ};
        double[] highs = {maxX, maxZ};
        for (int axis = 0; axis < 2; axis++) {
            if (Math.abs(moves[axis]) < 1.0E-9) {
                if (starts[axis] < lows[axis] || starts[axis] > highs[axis]) {
                    return false;
                }
                continue;
            }
            double a = (lows[axis] - starts[axis]) / moves[axis];
            double b = (highs[axis] - starts[axis]) / moves[axis];
            enter = Math.max(enter, Math.min(a, b));
            leave = Math.min(leave, Math.max(a, b));
        }
        return enter <= leave;
    }

    static double keel(ServerSubLevel ship) {
        return Math.max(0, ship.logicalPose().position().y() - ShipIndex.worldBox(ship).minY);
    }

    void tick(MinecraftServer server) {
        if (pilots.isEmpty()) {
            return;
        }
        pilots.entrySet().removeIf(entry -> !fly(entry.getValue()));
    }

    private boolean fly(Pilot pilot) {
        Optional<ServerSubLevel> found = ShipIndex.byId(pilot.level, pilot.ship);
        Entity npc = pilot.entity == null ? null : pilot.level.getEntity(pilot.entity);
        if (found.isEmpty() || (pilot.entity != null && (npc == null || !npc.isAlive()))) {
            if (pilot.controls != null) {
                pilot.controls.letGo(pilot.level);
            }
            return false;
        }
        ServerSubLevel ship = found.get();
        if (pilot.age++ % CONTROL_REFRESH == CONTROL_REFRESH - 1) {
            ShipControls fresh = controls(pilot.level, ship);
            if (fresh != null) {
                pilot.controls = fresh;
            }
        }
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid()) {
            return true;
        }
        Pose3dc pose = ship.logicalPose();
        Vector3dc position = pose.position();
        Vector3dc velocity = handle.getLinearVelocity();
        Vector3dc spin = handle.getAngularVelocity();
        com.craisinlord.talkbox.core.sequence.Vec3 forward = null;
        if (pilot.controls != null && pilot.controls.forward() != null) {
            Vec3 local = pilot.controls.forward();
            Vector3d world = pose.transformNormal(new Vector3d(local.x, local.y, local.z), new Vector3d());
            forward = new com.craisinlord.talkbox.core.sequence.Vec3(world.x, 0, world.z);
        }
        if (pilot.climb != null && position.y() >= pilot.climbTo - 1) {
            pilot.climb = null;
        }
        Autopilot active = pilot.climb != null ? pilot.climb : pilot.autopilot;
        Autopilot.Command command = active.step(new Autopilot.State(
                new com.craisinlord.talkbox.core.sequence.Vec3(position.x(), position.y(), position.z()),
                new com.craisinlord.talkbox.core.sequence.Vec3(velocity.x(), velocity.y(), velocity.z()), forward));
        double assist = active.order().assist();
        if (assist > 0) {
            Vector3d dv = new Vector3d(command.accel().x(), command.accel().y(), command.accel().z()).mul(Autopilot.TICK * assist);
            Vector3d up = pose.transformNormal(new Vector3d(0, 1, 0), new Vector3d());
            Vector3d level = up.cross(new Vector3d(0, 1, 0), new Vector3d());
            double lean = Math.atan2(level.length(), up.y);
            Vector3d wanted = level.lengthSquared() < 1.0E-12 ? new Vector3d() : level.normalize().mul(lean * LEVELING);
            Vector3d dw = new Vector3d(wanted).sub(spin);
            double wantedYaw = forward != null ? -command.yawError() * TURN_RATE : 0;
            dw.y = (wantedYaw - spin.y()) * DAMPING;
            handle.addLinearAndAngularVelocity(dv, dw.mul(assist));
        }
        if (pilot.controls != null) {
            pilot.controls.drive(pilot.level, command.throttle(), command.steer());
        }
        if (pilot.climb != null) {
            return true;
        }
        if (pilot.entity == null) {
            return true;
        }
        if (command.arrived() && !pilot.arrived) {
            pilot.arrived = true;
            ShipEvents.announce(pilot.level, Optional.of(npc), ShipIndex.position(ship), ShipEvents.SHIP_ARRIVED);
        }
        if (command.arrived() && pilot.autopilot.order().land()) {
            if (pilot.controls != null) {
                pilot.controls.letGo(pilot.level);
            }
            return false;
        }
        return true;
    }

    private ShipControls controls(ServerLevel level, ServerSubLevel ship) {
        try {
            return controlFinder == null ? null : controlFinder.apply(level, ship);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static void board(LivingEntity npc, ServerSubLevel ship, ShipControls controls) {
        if (npc.isPassenger()) {
            return;
        }
        BlockPos helm = controls == null ? null : controls.helm();
        Vec3 near = helm != null ? ShipIndex.plotToWorld(ship, Vec3.atCenterOf(helm)) : npc.position();
        AbilityStage.board(npc, near, SEAT_SEARCH);
    }

    static void place(ServerSubLevel ship, Vec3 aim) {
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid()) {
            return;
        }
        handle.teleport(new Vector3d(aim.x, aim.y, aim.z), ship.logicalPose().orientation());
        handle.addLinearAndAngularVelocity(new Vector3d(handle.getLinearVelocity()).negate(), new Vector3d(handle.getAngularVelocity()).negate());
    }
}
