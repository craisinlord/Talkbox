package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class ShipSmokeTests {
    private static final String ARENA = "smoke";
    private static final AtomicInteger NAMES = new AtomicInteger();

    private ShipSmokeTests() {}

    @GameTest(template = ARENA, timeoutTicks = 900, skyAccess = true)
    public static void npcsLiveOnAFlyingShip(GameTestHelper helper) {
        ServerSubLevel ship = deck(helper, 4, List.of(new Placed(new BlockPos(0, 5, 0), seat())));
        TalkboxNpcEntity pilot = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(1, 5, 0))));
        TalkboxNpcEntity walker = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(3, 5, 3))));
        Vec3 origin = vat(helper, Vec3.ZERO);
        Vec3 target = vat(helper, new Vec3(6, 6, 4));
        helper.runAfterDelay(5, () -> {
            PlaceRef.Point spot = ShipFrames.anchor(core(walker.position()), null);
            PlaceRef.Point corner = ShipFrames.anchor(core(Vec3.atBottomCenterOf(at(helper, new BlockPos(0, 5, 3)))), null);
            log("spot " + spot + " corner " + corner);
            helper.assertTrue(spot.onShip() && ship.getName().equals(spot.ship()), "The walker's spot was not tied to the ship: " + spot);
            helper.assertTrue(corner.onShip(), "The corner is not on the ship");
            Vec3 before = mc(ShipFrames.resolve(spot, null).orElseThrow());
            helper.assertTrue(AbilityStage.pilot(pilot, target, new PilotOrder(null, 4, 1, Double.NaN, false), false), "The NPC did not take the ship");
            AtomicInteger ticks = new AtomicInteger();
            AtomicInteger phase = new AtomicInteger();
            helper.succeedWhen(() -> {
                int t = ticks.incrementAndGet();
                if (t % 20 == 0) {
                    log("t=" + t + " ship " + rel(ship.logicalPose().position(), origin) + " walker " + walker.position().subtract(origin)
                            + " pilot seated " + pilot.isPassenger() + " up " + up(ship) + " v " + dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity());
                }
                if (phase.get() == 0) {
                    helper.assertTrue(AbilityStage.arrived(pilot, target).orElse(false), "Not there yet");
                    Vec3 after = mc(ShipFrames.resolve(spot, null).orElseThrow());
                    log("arrived at t=" + t + ", spot moved " + after.subtract(before) + ", walker off by " + walker.position().distanceTo(after));
                    helper.assertTrue(after.subtract(before).horizontalDistance() > 3, "The ship place did not move with the ship");
                    helper.assertTrue(walker.position().distanceTo(after) < 2.5, "The walker was left behind");
                    Vec3 goal = mc(ShipFrames.resolve(corner, null).orElseThrow());
                    walker.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0);
                    phase.set(1);
                    helper.fail("Walking now");
                }
                Vec3 goal = mc(ShipFrames.resolve(corner, null).orElseThrow());
                if (walker.getNavigation().isDone() && walker.position().distanceTo(goal) >= 1.6) {
                    walker.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0);
                }
                helper.assertTrue(walker.position().distanceTo(goal) < 1.6, "Still walking on deck");
                log("walked across the deck at t=" + t);
                AbilityStage.dismount(pilot, false);
                remove(helper, ship);
            });
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 600, skyAccess = true)
    public static void pilotsLandShips(GameTestHelper helper) {
        ServerSubLevel ship = deck(helper, 3, List.of(new Placed(new BlockPos(1, 5, 1), seat())));
        TalkboxNpcEntity pilot = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(0, 5, 0))));
        Vec3 origin = vat(helper, Vec3.ZERO);
        Vec3 pad = vat(helper, new Vec3(7.5, 2, 7.5));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(AbilityStage.pilot(pilot, pad, new PilotOrder(null, 4, 1, origin.y + 9, true), false), "The NPC did not take the ship");
            AtomicInteger ticks = new AtomicInteger();
            helper.succeedWhen(() -> {
                int t = ticks.incrementAndGet();
                if (t % 40 == 0) {
                    log("land t=" + t + " ship " + rel(ship.logicalPose().position(), origin) + " bottom " + (ship.boundingBox().minY() - origin.y));
                }
                helper.assertTrue(AbilityStage.arrived(pilot, pad).isEmpty(), "Still flying");
                double bottom = ship.boundingBox().minY() - origin.y;
                log("landed at t=" + t + " ship " + rel(ship.logicalPose().position(), origin) + " bottom " + bottom);
                helper.assertTrue(Math.abs(bottom - 2) < 0.6, "The ship did not come down on the pad: bottom at " + bottom);
                remove(helper, ship);
            });
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 600)
    public static void pilotsTurnShipsTowardTheirCourse(GameTestHelper helper) {
        BlockState wheel = block("simulated", "steering_wheel").defaultBlockState();
        if (wheel.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            wheel = wheel.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        }
        ServerSubLevel ship = deck(helper, 3, List.of(new Placed(new BlockPos(1, 5, 1), wheel), new Placed(new BlockPos(1, 5, 2), seat())));
        TalkboxNpcEntity pilot = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(0, 5, 0))));
        Vec3 origin = vat(helper, Vec3.ZERO);
        Vec3 target = vat(helper, new Vec3(30, 6, 1.5));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(AbilityStage.pilot(pilot, target, new PilotOrder(null, 3, 1, Double.NaN, false), false), "The NPC did not take the ship");
            AtomicInteger ticks = new AtomicInteger();
            helper.succeedWhen(() -> {
                int t = ticks.incrementAndGet();
                Vector3d ahead = ship.logicalPose().transformNormal(new Vector3d(0, 0, -1), new Vector3d());
                if (t % 20 == 0) {
                    log("turn t=" + t + " ship " + rel(ship.logicalPose().position(), origin) + " ahead " + ahead);
                }
                helper.assertTrue(ahead.x > 0.95, "Not facing the course yet");
                log("faced the course at t=" + t);
                AbilityStage.dismount(pilot, false);
                remove(helper, ship);
            });
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void pilotsWorkTheShipsControls(GameTestHelper helper) {
        BlockState lever = block("simulated", "throttle_lever").defaultBlockState();
        BlockState wheel = block("simulated", "steering_wheel").defaultBlockState();
        if (wheel.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            wheel = wheel.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        }
        ServerSubLevel ship = deck(helper, 4, List.of(new Placed(new BlockPos(1, 5, 1), lever), new Placed(new BlockPos(2, 5, 1), wheel),
                new Placed(new BlockPos(2, 5, 2), seat())));
        TalkboxNpcEntity npc = spawnAt(helper, Vec3.atBottomCenterOf(at(helper, new BlockPos(3, 5, 3))));
        Vec3 target = vat(helper, new Vec3(40, 4, 30));
        helper.runAfterDelay(5, () -> {
            List<String> described = AbilityHooks.ships().orElseThrow().describe(helper.getLevel(), npc.position());
            log("describe " + described);
            helper.assertTrue(described.stream().anyMatch(line -> line.contains("1 steering wheel(s), 1 throttle lever(s)")), "Controls not found: " + described);
            helper.assertTrue(AbilityStage.pilot(npc, target, new PilotOrder(null, 8, 0, Double.NaN, false), false), "The NPC did not take the ship");
            helper.runAfterDelay(10, () -> {
                int signal = throttle(helper.getLevel(), ship);
                log("throttle signal " + signal);
                helper.assertTrue(signal > 0, "The throttle was not pushed");
                AbilityStage.dismount(npc, false);
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(throttle(helper.getLevel(), ship) == 0, "The throttle was not let go");
                    remove(helper, ship);
                    helper.succeed();
                });
            });
        });
    }

    private record Placed(BlockPos pos, BlockState state) {}

    private static final Map<GameTestHelper, BlockPos> BASES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final AtomicInteger SLOTS = new AtomicInteger();

    private static BlockPos base(GameTestHelper helper) {
        return BASES.computeIfAbsent(helper, ignored -> {
            BlockPos base = new BlockPos(64 + 48 * SLOTS.getAndIncrement(), 140, 64);
            ServerLevel level = helper.getLevel();
            for (int cx = (base.getX() >> 4) - 1; cx <= (base.getX() + 16 >> 4) + 1; cx++) {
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

    private static Vec3 vat(GameTestHelper helper, Vec3 relative) {
        return Vec3.atLowerCornerOf(base(helper)).add(relative);
    }

    private static void put(GameTestHelper helper, BlockPos relative, BlockState state) {
        helper.getLevel().setBlock(at(helper, relative), state, 3);
    }

    private static ServerSubLevel deck(GameTestHelper helper, int size, List<Placed> extra) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                put(helper, new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            }
        }
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                BlockPos pos = new BlockPos(x, 4, z);
                put(helper, pos, Blocks.OAK_PLANKS.defaultBlockState());
                blocks.add(at(helper, pos));
            }
        }
        for (Placed placed : extra) {
            put(helper, placed.pos(), placed.state());
            blocks.add(at(helper, placed.pos()));
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, blocks.get(0), blocks, BoundingBox3i.from(blocks));
        ship.setName("smoke_ship_" + NAMES.incrementAndGet());
        return ship;
    }

    private static TalkboxNpcEntity spawnAt(GameTestHelper helper, Vec3 absolute) {
        TalkboxNpcEntity npc = TalkboxObjects.npcEntityType().create(helper.getLevel());
        npc.moveTo(absolute.x, absolute.y, absolute.z, 0f, 0f);
        helper.getLevel().addFreshEntity(npc);
        return npc;
    }

    private static int throttle(ServerLevel level, ServerSubLevel ship) {
        BlockPos center = ship.getPlot().getCenterBlock();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -12, -12), center.offset(12, 12, 12))) {
            if (level.getBlockEntity(pos) instanceof ThrottleLeverBlockEntity lever) {
                return lever.getState();
            }
        }
        return -1;
    }

    private static String rel(org.joml.Vector3dc pos, Vec3 origin) {
        return String.format(java.util.Locale.ROOT, "(%.2f, %.2f, %.2f)", pos.x() - origin.x, pos.y() - origin.y, pos.z() - origin.z);
    }

    private static Vector3d up(ServerSubLevel ship) {
        return ship.logicalPose().transformNormal(new Vector3d(0, 1, 0), new Vector3d());
    }

    private static void remove(GameTestHelper helper, ServerSubLevel ship) {
        SubLevelContainer container = SubLevelContainer.getContainer(helper.getLevel());
        if (container != null && !ship.isRemoved()) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    private static BlockState seat() {
        return block("create", "white_seat").defaultBlockState();
    }

    private static Block block(String namespace, String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private static com.craisinlord.talkbox.core.sequence.Vec3 core(Vec3 pos) {
        return new com.craisinlord.talkbox.core.sequence.Vec3(pos.x, pos.y, pos.z);
    }

    private static Vec3 mc(com.craisinlord.talkbox.core.sequence.Vec3 pos) {
        return new Vec3(pos.x(), pos.y(), pos.z());
    }

    private static void log(String message) {
        System.out.println("SHIPSMOKE " + message);
    }
}
