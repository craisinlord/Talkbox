package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.server.TalkboxServer;
import com.craisinlord.talkbox.core.ship.VoyageClock;
import com.craisinlord.talkbox.core.ship.VoyageSpec;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

final class VoyageRunner {
    private static final SubLevelLoadingTicketType<Unit> KEEP_LOADED = SubLevelLoadingTicketType.create(
            ResourceLocation.fromNamespaceAndPath(Talkbox.MOD_ID, "voyage"), Unit.CODEC);
    private static final TicketType<ChunkPos> NEARBY = TicketType.create("talkbox_voyage", Comparator.comparingLong(ChunkPos::toLong), 60);
    private static final int LOGIC_INTERVAL = 10;
    private static final int TICKET_RADIUS = 2;
    private static final double WATCH_RANGE = 96;
    private static final double SAILING_SLACK = 6;
    private static final double DOCKED_SLACK = 2;
    private static final double CAPTAIN_SEARCH = 8;
    static final int SETTLE = 3;
    private static final double HOLD_RESPONSE = 2;
    private static final double HOLD_SPEED = 4;

    private final ShipPilots pilots;
    private final Map<TbId, Track> tracks = new HashMap<>();
    private final List<Held> held = new ArrayList<>();
    private int age;
    BiPredicate<ServerLevel, Vec3> watcher = VoyageRunner::watched;

    VoyageRunner(ShipPilots pilots) {
        this.pilots = pilots;
    }

    private static final class Track {
        String phase;
        String issued;
        UUID ship;
        boolean adrift;
    }

    private record Held(ServerLevel level, UUID ship, Vec3 at, int from) {}

    record Step(boolean watched, boolean moved, String phase) {}

    void tick(MinecraftServer server) {
        if (age++ % LOGIC_INTERVAL == 0) {
            logic(server);
        }
        for (Held hold : held) {
            if (age >= hold.from()) {
                ShipIndex.byId(hold.level(), hold.ship()).ifPresent(ship -> still(ship, hold.at()));
            }
        }
    }

    boolean steering(UUID ship) {
        for (Track track : tracks.values()) {
            if (!track.adrift && ship.equals(track.ship)) {
                return true;
            }
        }
        return false;
    }

    void clear() {
        tracks.clear();
        held.clear();
    }

    private void logic(MinecraftServer server) {
        held.clear();
        Optional<TalkboxServer> running = RunningServer.get();
        if (running.isEmpty()) {
            return;
        }
        Set<TbId> seen = new HashSet<>();
        for (NpcDefinition npc : running.get().content().content().npcs()) {
            VoyageSpec spec = npc.plan().voyage();
            if (spec == null) {
                continue;
            }
            ServerLevel level = level(server, spec);
            if (level == null) {
                continue;
            }
            seen.add(npc.id());
            int time = (int) Math.floorMod(level.getDayTime(), 24000L);
            run(level, npc.id(), spec, VoyageClock.at(spec, time));
        }
        tracks.keySet().retainAll(seen);
        Set<UUID> driven = new HashSet<>();
        for (Track track : tracks.values()) {
            if (track.ship != null) {
                driven.add(track.ship);
            }
        }
        ShipTickets.keepOnly(server, KEEP_LOADED, driven);
    }

    Optional<Step> run(ServerLevel level, TbId npc, VoyageSpec spec, VoyageClock.State state) {
        Optional<ServerSubLevel> found = ShipIndex.named(level, spec.ship());
        if (found.isEmpty()) {
            Track lost = tracks.get(npc);
            if (lost != null) {
                lost.ship = null;
                lost.issued = null;
            }
            return Optional.empty();
        }
        ServerSubLevel ship = found.get();
        Track track = tracks.computeIfAbsent(npc, id -> new Track());
        if (!ship.getUniqueId().equals(track.ship)) {
            track.ship = ship.getUniqueId();
            track.issued = null;
        }
        keepLoaded(level, ship);
        Vec3 expected = SableShipFrames.mc(VoyageClock.expected(spec, state));
        Vec3 position = ShipIndex.position(ship);
        boolean watched = watcher.test(level, position) || watcher.test(level, expected);
        String phase = (state.docked() ? "docked:" : "sailing:") + state.stop();
        String previous = track.phase;
        track.phase = phase;
        boolean moved = false;
        boolean changed = previous != null && !previous.equals(phase);
        Optional<LivingEntity> captain = watched || changed ? captain(level, ship, npc) : Optional.empty();
        track.adrift = watched && captain.isEmpty() && !pilots.flying(ship.getUniqueId());
        if (!watched) {
            pilots.releaseShip(ship.getUniqueId());
            track.issued = null;
            double slack = state.docked() ? DOCKED_SLACK : SAILING_SLACK;
            Vec3 aim = expected.add(0, ShipPilots.keel(ship), 0);
            Vec3 hold = position;
            if (position.distanceTo(aim) > slack) {
                relocate(level, ship, aim);
                moved = true;
                hold = aim;
            }
            held.add(new Held(level, ship.getUniqueId(), hold, moved ? age + SETTLE : age));
        } else if (captain.isPresent() && (!phase.equals(track.issued) || !pilots.flying(ship.getUniqueId()) && !landed(spec, state))) {
            Vec3 target = SableShipFrames.mc(spec.stops().get(state.stop()).at().pos());
            if (pilots.pilot(captain.get(), target, spec.order(state.docked() && spec.land()), false)) {
                track.issued = phase;
            }
        }
        if (changed) {
            ShipEvents.announce(level, captain, position, state.docked() ? ShipEvents.VOYAGE_ARRIVED : ShipEvents.VOYAGE_DEPARTED);
        }
        return Optional.of(new Step(watched, moved, phase));
    }

    private static boolean landed(VoyageSpec spec, VoyageClock.State state) {
        return state.docked() && spec.land();
    }

    private void keepLoaded(ServerLevel level, ServerSubLevel ship) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            container.addForceLoadTicket(ship, KEEP_LOADED, Unit.INSTANCE);
        }
        ChunkPos chunk = new ChunkPos(net.minecraft.core.BlockPos.containing(ShipIndex.position(ship)));
        level.getChunkSource().addRegionTicket(NEARBY, chunk, TICKET_RADIUS, chunk);
    }

    private static boolean watched(ServerLevel level, Vec3 at) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.position().distanceTo(at) <= WATCH_RANGE) {
                return true;
            }
        }
        return false;
    }

    private static Optional<LivingEntity> captain(ServerLevel level, ServerSubLevel ship, TbId npc) {
        for (AABB box : List.of(ShipIndex.worldBox(ship).inflate(CAPTAIN_SEARCH), ShipIndex.plotBox(ship).inflate(CAPTAIN_SEARCH))) {
            List<LivingEntity> found = level.getEntitiesOfClass(LivingEntity.class, box,
                    entity -> entity.isAlive() && Talkbox.runtime().bindings().get(entity).filter(npc::equals).isPresent());
            if (!found.isEmpty()) {
                return Optional.of(found.get(0));
            }
        }
        return Optional.empty();
    }

    static void relocate(ServerLevel level, ServerSubLevel ship, Vec3 aim) {
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid()) {
            return;
        }
        Vec3 delta = aim.subtract(ShipIndex.position(ship));
        List<Entity> crew = crew(level, ship);
        ChunkPos target = new ChunkPos(net.minecraft.core.BlockPos.containing(aim));
        level.getChunkSource().addRegionTicket(NEARBY, target, TICKET_RADIUS, target);
        ShipPilots.place(ship, aim);
        for (Entity member : crew) {
            Vec3 to = member.position().add(delta);
            member.teleportTo(to.x, to.y, to.z);
        }
    }

    static List<Entity> crew(ServerLevel level, ServerSubLevel ship) {
        List<Entity> crew = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, ShipIndex.worldBox(ship).inflate(1, 3, 1), entity -> !entity.isPassenger() && !entity.isSpectator())) {
            if (ShipIndex.at(level, entity.position()).filter(found -> found.getUniqueId().equals(ship.getUniqueId())).isPresent()) {
                crew.add(entity);
            }
        }
        return crew;
    }

    static void still(ServerSubLevel ship, Vec3 at) {
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid()) {
            return;
        }
        Vector3d wanted = new Vector3d(at.x - ship.logicalPose().position().x(), at.y - ship.logicalPose().position().y(),
                at.z - ship.logicalPose().position().z()).mul(HOLD_RESPONSE);
        if (wanted.length() > HOLD_SPEED) {
            wanted.normalize(HOLD_SPEED);
        }
        handle.addLinearAndAngularVelocity(wanted.sub(handle.getLinearVelocity()), new Vector3d(handle.getAngularVelocity()).negate());
    }

    private static ServerLevel level(MinecraftServer server, VoyageSpec spec) {
        if (spec.dimension() == null) {
            return server.overworld();
        }
        List<ServerLevel> levels = SableShipFrames.levels(spec.dimension());
        return levels.isEmpty() ? null : levels.get(0);
    }


}
