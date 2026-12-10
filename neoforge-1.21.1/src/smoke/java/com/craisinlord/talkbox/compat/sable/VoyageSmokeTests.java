package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.TimeWindow;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.core.ship.VoyageClock;
import com.craisinlord.talkbox.core.ship.VoyageSpec;
import com.craisinlord.talkbox.core.ship.VoyageStop;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class VoyageSmokeTests {
    private static final String ARENA = "smoke";
    private static final AtomicInteger SLOTS = new AtomicInteger();
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final Map<GameTestHelper, BlockPos> BASES = new ConcurrentHashMap<>();

    private VoyageSmokeTests() {}

    @GameTest(template = ARENA, timeoutTicks = 300, skyAccess = true)
    public static void unwatchedShipsKeepTheTimetable(GameTestHelper helper) {
        ServerSubLevel ship = deck(helper, List.of());
        TalkboxNpcEntity crew = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(1, 5, 1))));
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            Vec3 start = position(ship);
            Vec3 crewStart = crew.position();
            VoyageSpec spec = spec(ship, start.add(0, ship.boundingBox().minY() - start.y, 0), 30, 0);
            VoyageRunner runner = new VoyageRunner(new ShipPilots(null));
            runner.watcher = (l, p) -> false;
            TbId npc = TbId.of("smoke", "voyager_" + NAMES.incrementAndGet());
            Optional<VoyageRunner.Step> sailing = runner.run(level, npc, spec, VoyageClock.at(spec, 5000));
            helper.assertTrue(sailing.isPresent() && sailing.get().moved() && !sailing.get().watched(), "The ship was not moved along its leg: " + sailing);
            log("after relocate ship " + position(ship).subtract(start));
            AtomicInteger ticks = new AtomicInteger();
            AtomicInteger phase = new AtomicInteger();
            java.util.concurrent.atomic.AtomicReference<Vec3> held = new java.util.concurrent.atomic.AtomicReference<>(start.add(15, 0, 0));
            helper.succeedWhen(() -> {
                int t = ticks.incrementAndGet();
                Vec3 now = position(ship);
                if (t > 3) {
                    VoyageRunner.still(ship, held.get());
                }
                if (t % 10 == 0 || t < 5) {
                    log("unwatched t=" + t + " ship " + now.subtract(start) + " crew " + crew.position().subtract(crewStart));
                }
                if (phase.get() == 0) {
                    helper.assertTrue(Math.abs(now.x - start.x - 15) < 1 && Math.abs(now.z - start.z) < 1, "Not mid-leg yet");
                    helper.assertTrue(crew.position().distanceTo(crewStart.add(15, 0, 0)) < 1.5, "The crew was left behind");
                    log("mid-leg at t=" + t + ", crew off by " + crew.position().distanceTo(crewStart.add(15, 0, 0)));
                    Optional<VoyageRunner.Step> docked = runner.run(level, npc, spec, VoyageClock.at(spec, 9000));
                    helper.assertTrue(docked.isPresent() && docked.get().moved() && docked.get().phase().startsWith("docked"), "The ship did not dock: " + docked);
                    phase.set(1);
                    held.set(start.add(30, 0, 0));
                    ticks.set(0);
                    helper.fail("Docking now");
                }
                helper.assertTrue(Math.abs(now.x - start.x - 30) < 1, "Not docked yet");
                helper.assertTrue(ticks.get() > 40, "Waiting to see the ship hold still");
                helper.assertTrue(Math.abs(now.y - start.y) < 0.3, "The held ship drifted: " + now.subtract(start));
                helper.assertTrue(crew.position().distanceTo(crewStart.add(30, 0, 0)) < 1.5, "The crew missed the second stop");
                Optional<VoyageRunner.Step> still = runner.run(level, npc, spec, VoyageClock.at(spec, 9100));
                helper.assertTrue(still.isPresent() && !still.get().moved(), "A docked ship was moved again");
                log("docked at t=" + t);
                crew.discard();
                remove(helper, ship);
            });
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 600, skyAccess = true)
    public static void watchedCaptainsSailTheLeg(GameTestHelper helper) {
        ServerSubLevel ship = deck(helper, List.of(new BlockPos(1, 5, 1)));
        TalkboxNpcEntity captain = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(0, 5, 0))));
        TbId npc = TbId.of("smoke", "captain_" + NAMES.incrementAndGet());
        captain.setNpcId(npc.toString());
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            Vec3 start = position(ship);
            VoyageSpec spec = spec(ship, start.add(0, ship.boundingBox().minY() - start.y, 0), 14, 1);
            ShipPilots pilots = new ShipPilots(null);
            VoyageRunner runner = new VoyageRunner(pilots);
            runner.watcher = (l, p) -> true;
            Optional<VoyageRunner.Step> step = runner.run(level, npc, spec, VoyageClock.at(spec, 5000));
            helper.assertTrue(step.isPresent() && step.get().watched() && !step.get().moved(), "A watched ship was moved: " + step);
            helper.assertTrue(pilots.flying(ship.getUniqueId()), "The captain did not take the ship");
            Vec3 stop = new Vec3(start.x + 14, 0, start.z);
            AtomicInteger ticks = new AtomicInteger();
            helper.succeedWhen(() -> {
                int t = ticks.incrementAndGet();
                pilots.tick(level.getServer());
                Vec3 now = position(ship);
                if (t % 20 == 0) {
                    log("watched t=" + t + " ship " + now.subtract(start) + " seated " + captain.isPassenger());
                    runner.run(level, npc, spec, VoyageClock.at(spec, 5000 + t));
                }
                helper.assertTrue(Math.hypot(now.x - stop.x, now.z - stop.z) < 3, "Not at the stop yet");
                log("sailed the leg at t=" + t + " seated " + captain.isPassenger());
                pilots.releaseShip(ship.getUniqueId());
                captain.stopRiding();
                captain.discard();
                remove(helper, ship);
            });
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 400, skyAccess = true)
    public static void shipQueriesSeeTheCrew(GameTestHelper helper) {
        ServerSubLevel ship = deck(helper, List.of(new BlockPos(1, 5, 1)));
        TalkboxNpcEntity crew = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(0, 5, 0))));
        TalkboxNpcEntity ashore = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(9, 2, 9))));
        helper.runAfterDelay(5, () -> {
            String name = ship.getName();
            helper.assertTrue(ShipFrames.carrying(crew.getUUID()).filter(name::equals).isPresent(), "The crew is not seen aboard");
            helper.assertTrue(ShipFrames.carrying(ashore.getUUID()).isEmpty(), "The NPC ashore is seen aboard");
            double near = ShipFrames.distance(name, crew.getUUID()).orElse(-1);
            double far = ShipFrames.distance(name, ashore.getUUID()).orElse(-1);
            log("queries: crew distance " + near + ", ashore " + far + ", speed " + ShipFrames.speed(null, name));
            helper.assertTrue(near >= 0 && near < 0.5, "The crew is not at the hull: " + near);
            helper.assertTrue(far > 5, "The NPC ashore is too close: " + far);
            helper.assertTrue(ShipFrames.distance("no_such_ship", crew.getUUID()).isEmpty(), "A missing ship has a distance");
            com.craisinlord.talkbox.core.sequence.Vec3 bow = ShipFrames.resolve(null, name, new com.craisinlord.talkbox.core.sequence.Vec3(0, 3, 0)).orElseThrow();
            helper.assertTrue(Math.abs(bow.y() - position(ship).y - 3) < 1.5, "The ship frame is off: " + bow);
            Vec3 start = position(ship);
            Vec3 target = start.add(10, 1, 0);
            helper.assertTrue(AbilityStage.pilot(crew, target, new PilotOrder(name, 4, 1, Double.NaN, false), false), "The crew did not take the ship");
            helper.assertTrue(AbilityStage.piloting(crew), "The pilot is not reported as flying");
            helper.assertFalse(AbilityStage.piloting(ashore), "The NPC ashore is reported as flying");
            AtomicInteger ticks = new AtomicInteger();
            helper.succeedWhen(() -> {
                int t = ticks.incrementAndGet();
                double speed = ShipFrames.speed(null, name).orElse(0);
                helper.assertTrue(speed > 0.5, "Not moving yet");
                log("queries: moving at " + speed + " after " + t + " ticks, piloting " + AbilityStage.piloting(crew));
                AbilityStage.dismount(crew, false);
                helper.assertFalse(AbilityStage.piloting(crew), "The pilot still flies after letting go");
                crew.discard();
                ashore.discard();
                remove(helper, ship);
            });
        });
    }

    private static VoyageSpec spec(ServerSubLevel ship, Vec3 from, double distance, double rise) {
        PlaceRef.Point a = new PlaceRef.Point(core(from), null);
        PlaceRef.Point b = new PlaceRef.Point(core(from.add(distance, rise, 0)), null);
        return new VoyageSpec(ship.getName(), List.of(
                new VoyageStop("harbor", a, new TimeWindow(0, 2000, null)),
                new VoyageStop("island", b, new TimeWindow(8000, 10000, null))), 4, 1, Double.NaN, false);
    }

    private static BlockPos base(GameTestHelper helper) {
        return BASES.computeIfAbsent(helper, ignored -> {
            BlockPos base = new BlockPos(64 + 64 * SLOTS.getAndIncrement(), 140, 256);
            ServerLevel level = helper.getLevel();
            for (int cx = (base.getX() >> 4) - 1; cx <= (base.getX() + 48 >> 4) + 1; cx++) {
                for (int cz = (base.getZ() >> 4) - 1; cz <= (base.getZ() + 16 >> 4) + 1; cz++) {
                    level.setChunkForced(cx, cz, true);
                }
            }
            return base;
        });
    }

    private static BlockPos at(GameTestHelper helper, BlockPos relative) {
        return base(helper).offset(relative);
    }

    private static ServerSubLevel deck(GameTestHelper helper, List<BlockPos> seats) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                BlockPos pos = at(helper, new BlockPos(x, 4, z));
                level.setBlock(pos, Blocks.OAK_PLANKS.defaultBlockState(), 3);
                blocks.add(pos);
            }
        }
        BlockState seat = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "white_seat")).defaultBlockState();
        for (BlockPos relative : seats) {
            BlockPos pos = at(helper, relative);
            level.setBlock(pos, seat, 3);
            blocks.add(pos);
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, blocks.get(0), blocks, BoundingBox3i.from(blocks));
        ship.setName("voyage_ship_" + NAMES.incrementAndGet());
        return ship;
    }

    private static TalkboxNpcEntity spawnAt(GameTestHelper helper, Vec3 absolute) {
        TalkboxNpcEntity npc = TalkboxObjects.npcEntityType().create(helper.getLevel());
        npc.moveTo(absolute.x, absolute.y, absolute.z, 0f, 0f);
        helper.getLevel().addFreshEntity(npc);
        return npc;
    }

    private static Vec3 position(ServerSubLevel ship) {
        return new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z());
    }

    private static void remove(GameTestHelper helper, ServerSubLevel ship) {
        SubLevelContainer container = SubLevelContainer.getContainer(helper.getLevel());
        if (container != null && !ship.isRemoved()) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    private static com.craisinlord.talkbox.core.sequence.Vec3 core(Vec3 pos) {
        return new com.craisinlord.talkbox.core.sequence.Vec3(pos.x, pos.y, pos.z);
    }

    private static void log(String message) {
        System.out.println("SHIPSMOKE " + message);
    }
}
