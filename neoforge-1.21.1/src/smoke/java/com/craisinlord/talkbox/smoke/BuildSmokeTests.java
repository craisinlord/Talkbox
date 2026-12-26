package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.construct.BuildControl;
import com.craisinlord.talkbox.core.construct.BuildJob;
import com.craisinlord.talkbox.core.construct.BuildMemory;
import com.craisinlord.talkbox.core.construct.BuildRequest;
import com.craisinlord.talkbox.core.construct.BuildSite;
import com.craisinlord.talkbox.core.construct.BuildStage;
import com.craisinlord.talkbox.core.construct.BuildStatus;
import com.craisinlord.talkbox.core.construct.Lands;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.net.frame.FrameCodec;
import com.craisinlord.talkbox.core.net.message.ClientReady;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.server.BuildBridge;
import com.craisinlord.talkbox.core.server.ReloadReport;
import com.craisinlord.talkbox.core.server.TalkboxServer;
import com.craisinlord.talkbox.mc.construct.McBuildStage;
import com.craisinlord.talkbox.mc.server.McPieces;
import com.mojang.authlib.GameProfile;
import dev.tysontheember.embersteamsandclaims.claim.Claim;
import dev.tysontheember.embersteamsandclaims.claim.ClaimStore;
import dev.tysontheember.embersteamsandclaims.team.Team;
import dev.tysontheember.embersteamsandclaims.team.TeamStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class BuildSmokeTests {
    private static final String ARENA = "smoke";
    private static final String FOUNTAIN = "integrated_villages:oasis_village/fountain/oasis_village_fountain";
    private static final String BLACKSMITH = "integrated_villages:oasis_village/house/oasis_village_blacksmith";
    private static final TbId RESTORED = TbId.parse("talkbox:smoke/fountain_restored");
    private static final TbId OVERWORLD = TbId.parse("minecraft:overworld");

    private BuildSmokeTests() {}

    @GameTest(template = ARENA, timeoutTicks = 1200, skyAccess = true)
    public static void theOasisFountainRefills(GameTestHelper helper) throws IOException {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        Path pack = Path.of(System.getProperty("talkbox.smokePack", "."), "kubejs", "data");
        Path dry = pack.resolve("integrated_villages/structure/oasis_village/fountain/oasis_village_fountain.nbt");
        Path wet = pack.resolve("integrated_minecraft/structure/oasis/fountain_restored.nbt");
        helper.assertTrue(Files.isRegularFile(dry) && Files.isRegularFile(wet), "The pack's fountain files are missing under " + pack);
        load(level, FOUNTAIN, dry);
        load(level, RESTORED.toString(), wet);
        Structure village = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse("integrated_villages:oasis_village"));
        helper.assertTrue(village != null, "There is no oasis village");
        PoolElementStructurePiece fountain = generate(helper, village, 200);
        BlockPos origin = fountain.getPosition();
        List<BlockPos> water = water(level, RESTORED, origin, fountain.getRotation());
        helper.assertTrue(water.size() == 138, "The restored fountain has " + water.size() + " water blocks");
        long already = water.stream().filter(pos -> !level.getFluidState(pos).isEmpty()).count();
        helper.assertTrue(already == 0, "The generated fountain is not dry: " + already);
        BlockPos guarded = water.get(water.size() / 2);
        level.setBlock(guarded, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        BlockPos near = fountain.getBoundingBox().getCenter().offset(40, 0, 0);
        BuildRequest request = new BuildRequest(TbId.parse("talkbox:smoke/fountain"), RESTORED, TbId.parse(FOUNTAIN), new BuildSite.Piece(FOUNTAIN),
                40, true, false, null);
        BuildControl.Outcome outcome = builds().start(request, OVERWORLD, vec(near), false);
        log(outcome.message() + ", rotation " + fountain.getRotation());
        helper.assertTrue(outcome.started(), outcome.message());
        AtomicInteger ticks = new AtomicInteger();
        helper.succeedWhen(() -> {
            int t = ticks.incrementAndGet();
            BuildJob job = job("talkbox:smoke/fountain");
            if (t % 20 == 0) {
                log("fountain t=" + t + " " + job.percent() + "% wet " + water.stream().filter(pos -> level.getFluidState(pos).getType().isSame(Fluids.WATER)).count());
            }
            helper.assertTrue(job.state() != BuildJob.State.BUILDING, "Still building");
            helper.assertTrue(t > 200, "Letting the water run");
            List<BlockPos> empty = water.stream().filter(pos -> !pos.equals(guarded) && !level.getFluidState(pos).getType().isSame(Fluids.WATER)).toList();
            log("fountain dry spots " + empty.size() + " of " + water.size() + " " + empty.stream().map(pos -> pos.subtract(origin)).toList());
            helper.assertTrue(empty.size() <= 4, "The water did not hold: " + empty.size() + " dry spots");
            helper.assertTrue(level.getBlockState(guarded).is(Blocks.DIAMOND_BLOCK), "A player's block was overwritten");
            BuildControl.Outcome again = builds().start(request, OVERWORLD, vec(near), false);
            helper.assertTrue(again.message().contains("already built"), "It was built twice: " + again.message());
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1200, skyAccess = true, batch = "builds")
    public static void thePackCutsceneRefillsTheFountain(GameTestHelper helper) throws IOException {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        Path pack = Path.of(System.getProperty("talkbox.smokePack", "."), "kubejs", "data");
        TbId restored = TbId.parse("integrated_minecraft:oasis/fountain_restored");
        load(level, FOUNTAIN, pack.resolve("integrated_villages/structure/oasis_village/fountain/oasis_village_fountain.nbt"));
        load(level, restored.toString(), pack.resolve("integrated_minecraft/structure/oasis/fountain_restored.nbt"));
        Structure village = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse("integrated_villages:oasis_village"));
        PoolElementStructurePiece fountain = generate(helper, village, 300);
        TalkboxServer server = RunningServer.get().orElseThrow();
        String json = Files.readString(pack.resolve("integrated_minecraft/talkbox/sequence/oasis/fountain_restored.json"));
        ReloadReport report = server.onContentReload(Map.of("sequence", Map.of(restored, json)));
        log("content: " + report.summary() + " " + report.problems());
        helper.assertTrue(report.success() && server.knownIds("sequence").contains(restored), "The cutscene did not load: " + report.problems());
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("5f0c1f0e-2b1c-4b64-9d0e-0a51500a5150"), "Builder"));
        BlockPos middle = fountain.getBoundingBox().getCenter();
        player.setPos(middle.getX(), middle.getY() + 8, middle.getZ());
        join(player);
        List<BlockPos> water = water(level, restored, fountain.getPosition(), fountain.getRotation());
        AtomicInteger phase = new AtomicInteger();
        helper.succeedWhen(() -> {
            if (phase.get() == 0) {
                helper.assertTrue(joined(player), "Not joined yet");
                helper.assertTrue(server.startSequence(player.getUUID(), restored).isPresent(), "The cutscene did not start");
                phase.set(1);
            }
            helper.assertTrue(server.variable(player.getUUID(), null, "village.water").isPresent(), "The flag is not set yet");
            log("cutscene: flag " + server.variable(player.getUUID(), null, "village.water") + ", state " + job("integrated_minecraft:oasis/fountain").state());
            long wet = water.stream().filter(pos -> level.getFluidState(pos).getType().isSame(Fluids.WATER)).count();
            helper.assertTrue(wet == water.size(), "Only " + wet + " of " + water.size() + " spots are wet");
            leave(player);
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1200, skyAccess = true)
    public static void buildingsMatchTheirTemplateAndSpareChests(GameTestHelper helper) {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(1200, 150, 1200);
        BlockPos control = new BlockPos(1300, 150, 1200);
        force(level, new BoundingBox(1150, 150, 1150, 1350, 180, 1250));
        StructureTemplate template = level.getStructureManager().get(ResourceLocation.parse(BLACKSMITH)).orElseThrow();
        template.placeInWorld(level, control, control, new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), level.random, 2);
        BlockPos stored = StructureTemplate.calculateRelativePosition(new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), new BlockPos(3, 1, 3))
                .offset(origin);
        level.setBlock(stored, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, net.minecraft.core.Direction.EAST), 3);
        ((ChestBlockEntity) level.getBlockEntity(stored)).setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
        BuildRequest request = new BuildRequest(TbId.parse("talkbox:smoke/blacksmith"), TbId.parse(BLACKSMITH), null,
                new BuildSite.At(origin.getX(), origin.getY(), origin.getZ(), 1, null), 2000, false, true, null);
        BuildControl.Outcome outcome = builds().start(request, OVERWORLD, vec(origin), false);
        helper.assertTrue(outcome.started(), outcome.message());
        BoundingBox box = template.getBoundingBox(new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), origin);
        helper.succeedWhen(() -> {
            helper.assertTrue(job("talkbox:smoke/blacksmith").state() != BuildJob.State.BUILDING, "Still building");
            int blocks = 0;
            List<String> wrong = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                Block want = level.getBlockState(pos.subtract(origin).offset(control)).getBlock();
                Block got = level.getBlockState(pos).getBlock();
                if (want != Blocks.AIR) {
                    blocks++;
                }
                if (want != got && want != Blocks.JIGSAW && !pos.equals(stored)) {
                    wrong.add(pos.subtract(origin) + " " + want + " / " + got);
                }
            }
            log("blacksmith: " + blocks + " blocks, " + wrong.size() + " differ " + wrong.stream().limit(10).toList());
            helper.assertTrue(blocks > 2000, "Only " + blocks + " blocks to compare");
            helper.assertTrue(wrong.isEmpty(), wrong.size() + " blocks differ from the template");
            helper.assertTrue(level.getBlockEntity(stored) instanceof ChestBlockEntity chest && chest.getItem(0).getCount() == 7, "The chest was replaced");
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void halfFinishedBuildsResume(GameTestHelper helper) {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(1600, 150, 1200);
        force(level, new BoundingBox(1590, 150, 1190, 1640, 180, 1240));
        BuildRequest request = new BuildRequest(TbId.parse("talkbox:smoke/resume"), TbId.parse(BLACKSMITH), null,
                new BuildSite.At(origin.getX(), origin.getY(), origin.getZ(), 0, OVERWORLD), 20, false, false, null);
        BuildStage first = new McBuildStage(Talkbox.runtime().platform().orElseThrow());
        BuildJob job = new BuildJob(request, first.locate(request, OVERWORLD, vec(origin), null));
        BuildStage.Progress half = run(first, job, 1000);
        helper.assertTrue(half.status() == BuildStage.Status.WORKING && half.cursor() > 0, "It should be half built: " + half);
        BuildMemory memory = new BuildMemory();
        memory.put(job);
        BuildJob loaded = BuildMemory.decode(memory.encode()).job(job.key()).orElseThrow();
        helper.assertTrue(loaded.cursor() == half.cursor() && loaded.request().structure().equals(request.structure()), "The saved build changed");
        BuildStage second = new McBuildStage(Talkbox.runtime().platform().orElseThrow());
        BuildStage.Progress next = run(second, loaded, 1);
        helper.assertTrue(next.cursor() > half.cursor(), "It started over: " + half + " then " + next);
        BuildStage.Progress end = next;
        for (int i = 0; i < 50 && end.status() == BuildStage.Status.WORKING; i++) {
            end = run(second, loaded, 1000);
        }
        log("resume: " + half + " then " + next + " then " + end);
        helper.assertTrue(end.status() == BuildStage.Status.FINISHED, "It did not finish: " + end);
        BuildJob away = new BuildJob(request, new BuildStage.Place(OVERWORLD, 90_000, 150, 90_000, 0, null));
        helper.assertTrue(second.advance(away, 100).status() == BuildStage.Status.WAITING, "It built in an unloaded chunk");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 1600, skyAccess = true, batch = "villages")
    public static void villagesKeepTheirOwnProgress(GameTestHelper helper) throws IOException {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        Path pack = Path.of(System.getProperty("talkbox.smokePack", "."), "kubejs", "data");
        load(level, FOUNTAIN, pack.resolve("integrated_villages/structure/oasis_village/fountain/oasis_village_fountain.nbt"));
        load(level, RESTORED.toString(), pack.resolve("integrated_minecraft/structure/oasis/fountain_restored.nbt"));
        Structure oasis = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse("integrated_villages:oasis_village"));
        PoolElementStructurePiece first = generate(helper, oasis, 400);
        PoolElementStructurePiece second = generate(helper, oasis, 450);
        TalkboxServer server = RunningServer.get().orElseThrow();
        TbId errand = TbId.parse("talkbox:smoke/errand");
        String build = "{\"type\":\"build\",\"id\":\"talkbox:smoke/away\",\"structure\":\"" + RESTORED + "\",\"replaces\":\"" + FOUNTAIN
                + "\",\"piece\":\"" + FOUNTAIN + "\",\"speed\":4000,\"flag\":\"village.water\"}";
        String quest = "{\"format\":1,\"title\":\"Errand\",\"stages\":[{\"key\":\"go\",\"objectives\":[{\"key\":\"back\",\"type\":\"condition\","
                + "\"condition\":\"player.errand\",\"label\":\"Go\"}]}],\"rewards\":[" + build + "],\"auto_complete\":true}";
        ReloadReport report = server.onContentReload(Map.of("quest", Map.of(errand, quest)));
        log("quest: " + report.summary() + " " + report.problems());
        helper.assertTrue(report.success() && server.knownIds("quest").contains(errand), "The quest did not load: " + report.problems());
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("5f0c1f0e-2b1c-4b64-9d0e-0a51500a5151"), "Traveller"));
        UUID id = player.getUUID();
        stand(player, first);
        join(player);
        List<BlockPos> water = water(level, RESTORED, first.getPosition(), first.getRotation());
        List<BlockPos> other = water(level, RESTORED, second.getPosition(), second.getRotation());
        AtomicInteger phase = new AtomicInteger();
        AtomicInteger since = new AtomicInteger();
        helper.succeedWhen(() -> {
            switch (phase.get()) {
                case 0 -> {
                    helper.assertTrue(joined(player) && server.villages().current(id).isPresent(), "Not in the first village yet");
                    log("first village " + server.villages().current(id).orElseThrow());
                    server.setVariable(id, null, "village.well", Value.of(true));
                    helper.assertTrue(startQuest(server, id, errand), "The quest did not start");
                    stand(player, second);
                    phase.set(1);
                    helper.fail("Travelling");
                }
                case 1 -> {
                    helper.assertTrue(server.villages().current(id).map(village -> village.chunkX() >= 450).orElse(false), "Not in the second village yet");
                    helper.assertTrue(server.variable(id, null, "village.well").isEmpty(), "Progress leaked into another village");
                    player.setPos(0, 200, 0);
                    server.setVariable(id, null, "player.errand", Value.of(true));
                    phase.set(2);
                    helper.fail("Going far away");
                }
                case 2 -> {
                    BuildJob job = job("talkbox:smoke/away");
                    helper.assertTrue(job.x() == first.getPosition().getX() && job.z() == first.getPosition().getZ(), "It built in the wrong village");
                    helper.assertTrue(job.state() == BuildJob.State.DONE, "Still building");
                    helper.assertTrue(server.variable(id, null, "village.water").isEmpty(), "The flag reached the last visited village");
                    helper.assertTrue(wet(level, other) == 0, "The second village got water");
                    stand(player, first);
                    phase.set(3);
                    helper.fail("Coming back");
                }
                case 3 -> {
                    helper.assertTrue(server.variable(id, null, "village.water").isPresent() && server.variable(id, null, "village.well").isPresent(),
                            "The first village forgot its progress");
                    helper.assertTrue(wet(level, water) == water.size(), "Not full yet");
                    log("reset: " + builds().reset(TbId.parse("talkbox:smoke/away"), OVERWORLD, vec(first.getPosition())).message());
                    phase.set(4);
                    helper.fail("Taking it back");
                }
                default -> {
                    helper.assertTrue(builds().jobs().stream().noneMatch(job -> job.id().path().equals("smoke/away")), "Still taking it back");
                    helper.assertTrue(since.incrementAndGet() > 200, "Letting the water run off");
                    helper.assertTrue(server.variable(id, null, "village.water").isEmpty(), "The flag was not cleared");
                    helper.assertTrue(wet(level, water) == 0, wet(level, water) + " spots stayed wet");
                    leave(player);
                }
            }
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1600, skyAccess = true, batch = "stages")
    public static void stagedBuildsTakeMaterialsWorkersAndResidents(GameTestHelper helper) {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(2000, -60, 2000);
        force(level, new BoundingBox(1960, -60, 1960, 2060, -30, 2060));
        TalkboxServer server = RunningServer.get().orElseThrow();
        TbId house = TbId.parse("talkbox:smoke/house");
        String build = "{\"type\":\"build\",\"id\":\"" + house + "\",\"structure\":\"" + BLACKSMITH + "\",\"at\":[2000,-60,2000],\"rotation\":90,"
                + "\"speed\":200,\"entities\":false,\"workers\":2,\"flag\":\"global.smoke_house\",\"stages\":["
                + "{\"key\":\"base\",\"percent\":30,\"needs\":[{\"item\":\"cobblestone\",\"count\":10},{\"item\":\"#minecraft:planks\",\"count\":4}]},"
                + "{\"key\":\"rest\"}],\"residents\":[{\"npc\":\"talkbox:smoke/mason\",\"at\":[-2,1,-2]},"
                + "{\"profession\":\"farmer\",\"at\":[-3,1,-3]}]}";
        String broken = "{\"type\":\"build\",\"structure\":\"talkbox:smoke/nowhere\",\"replaces\":\"" + BLACKSMITH + "\",\"piece\":\"" + FOUNTAIN
                + "\",\"needs\":[{\"item\":\"minecraft:not_an_item\"}],\"workers\":{\"npcs\":[\"talkbox:smoke/nobody\"]}}";
        ReloadReport report = server.onContentReload(Map.of(
                "npc", Map.of(TbId.parse("talkbox:smoke/mason"), "{\"format\":1,\"name\":\"Mason\"}"),
                "sequence", Map.of(house, scene(build), TbId.parse("talkbox:smoke/broken"), scene(broken),
                        TbId.parse("talkbox:smoke/supply"), scene("{\"type\":\"supply_build\",\"id\":\"" + house + "\"}"))));
        log("house content: " + report.summary() + " " + report.problems());
        helper.assertTrue(report.success() && report.errors() == 0, "The scenes did not load: " + report.problems());
        List<Villager> helpers = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Villager villager = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            villager.setPos(1990 + i, -60, 1990);
            level.addFreshEntity(villager);
            helpers.add(villager);
        }
        BoundingBox box = level.getStructureManager().get(ResourceLocation.parse(BLACKSMITH)).orElseThrow()
                .getBoundingBox(new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), origin);
        BlockPos.betweenClosed(box.minX() + 2, -60, box.minZ() + 2, box.minX() + 5, -58, box.minZ() + 5)
                .forEach(pos -> level.setBlock(pos, Blocks.RED_SAND.defaultBlockState(), 2));
        List<BlockState> before = states(level, box);
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("5f0c1f0e-2b1c-4b64-9d0e-0a51500a5152"), "Supplier"));
        player.setPos(1995, -60, 1985);
        join(player);
        UUID id = player.getUUID();
        AtomicInteger phase = new AtomicInteger();
        AtomicInteger mostWorkers = new AtomicInteger();
        AtomicInteger swings = new AtomicInteger();
        List<Double> walked = new ArrayList<>(List.of(0.0));
        List<Vec3> starts = helpers.stream().map(villager -> vec(villager.blockPosition())).toList();
        helper.succeedWhen(() -> {
            for (int i = 0; i < helpers.size(); i++) {
                walked.set(0, Math.max(walked.get(0), vec(helpers.get(i).blockPosition()).distanceTo(starts.get(i))));
                swings.addAndGet(helpers.get(i).swinging ? 1 : 0);
            }
            switch (phase.get()) {
                case 0 -> {
                    helper.assertTrue(joined(player), "Not joined yet");
                    helper.assertTrue(server.startSequence(id, house).isPresent(), "The build scene did not start");
                    phase.set(1);
                    helper.fail("Starting");
                }
                case 1 -> {
                    BuildJob job = job(house.toString());
                    helper.assertTrue(job.state() == BuildJob.State.GATHERING, "It should wait for materials, but is " + job.state());
                    helper.assertTrue(states(level, box).equals(before), "It built without materials");
                    List<String> problems = builds().problems();
                    log("warnings: " + problems);
                    helper.assertTrue(problems.stream().anyMatch(line -> line.contains("no structure file talkbox:smoke/nowhere"))
                            && problems.stream().anyMatch(line -> line.contains("no item minecraft:not_an_item"))
                            && problems.stream().anyMatch(line -> line.contains("no NPC talkbox:smoke/nobody"))
                            && problems.stream().noneMatch(line -> line.contains("smoke/house")), "The warnings are wrong: " + problems);
                    player.getInventory().clearContent();
                    player.getInventory().add(new ItemStack(Items.COBBLESTONE, 25));
                    player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 3));
                    server.startSequence(id, TbId.parse("talkbox:smoke/supply"));
                    phase.set(2);
                    helper.fail("Bringing some");
                }
                case 2 -> {
                    BuildJob job = job(house.toString());
                    helper.assertTrue(job.status().missingItems() == 1, "Expected one plank to go, but missing " + job.missing());
                    helper.assertTrue(player.getInventory().countItem(Items.COBBLESTONE) == 15 && player.getInventory().countItem(Items.OAK_PLANKS) == 0,
                            "It took the wrong amount");
                    helper.assertTrue(job.state() == BuildJob.State.GATHERING, "It started too early");
                    player.getInventory().add(new ItemStack(Items.BIRCH_PLANKS, 5));
                    phase.set(3);
                    helper.fail("Bringing the rest");
                }
                case 3 -> {
                    helper.assertTrue(server.startSequence(id, TbId.parse("talkbox:smoke/supply")).isPresent(), "Still in the last scene");
                    phase.set(4);
                    helper.fail("Building");
                }
                case 4 -> {
                    BuildJob job = job(house.toString());
                    mostWorkers.set(Math.max(mostWorkers.get(), ((McBuildStage) Talkbox.runtime().platform().orElseThrow().buildStage()).workers(job.key())));
                    helper.assertTrue(job.state() == BuildJob.State.DONE, "Still building " + job.percent());
                    log("house: workers " + mostWorkers.get() + ", walked " + walked.get(0) + ", swing ticks " + swings.get());
                    helper.assertTrue(player.getInventory().countItem(Items.BIRCH_PLANKS) == 4, "It took too many planks");
                    helper.assertTrue(mostWorkers.get() == 2, "Expected two workers, but had " + mostWorkers.get());
                    helper.assertTrue(walked.get(0) > 5 && swings.get() > 0, "The workers did nothing");
                    helper.assertTrue(((McBuildStage) Talkbox.runtime().platform().orElseThrow().buildStage()).workers(job.key()) == 0, "The workers were not let go");
                    helper.assertTrue(server.variable(id, null, "global.smoke_house").isPresent(), "The flag is not set");
                    List<net.minecraft.world.entity.Entity> arrived = job.arrived().stream().map(uuid -> level.getEntity(UUID.fromString(uuid))).toList();
                    log("residents: " + arrived);
                    helper.assertTrue(arrived.size() == 2 && !arrived.contains(null), "Expected two residents");
                    helper.assertTrue(Talkbox.runtime().bindings().get(arrived.get(0)).filter(TbId.parse("talkbox:smoke/mason")::equals).isPresent(),
                            "The mason is not an NPC");
                    phase.set(5);
                    helper.runAfterDelay(100, () -> phase.set(6));
                    helper.fail("Settling in");
                }
                case 5 -> helper.fail("Settling in");
                case 6 -> {
                    BuildJob job = job(house.toString());
                    Villager farmer = (Villager) level.getEntity(UUID.fromString(job.arrived().get(1)));
                    helper.assertTrue(farmer.getVillagerData().getProfession() == VillagerProfession.FARMER, "The farmer lost the job");
                    helper.assertTrue(!farmer.getOffers().isEmpty(), "The farmer has no trades");
                    log("mason: " + server.commands().behavior(Talkbox.runtime().bindings().handle(level.getEntity(UUID.fromString(job.arrived().get(0)))).orElseThrow(), "status", null));
                    log("reset: " + builds().reset(house, OVERWORLD, vec(origin)).message());
                    phase.set(7);
                    helper.fail("Taking it back");
                }
                default -> {
                    helper.assertTrue(builds().jobs().stream().noneMatch(job -> job.id().equals(house)), "Still taking it back");
                    List<BlockState> after = states(level, box);
                    int wrong = 0;
                    Map<String, Integer> kinds = new TreeMap<>();
                    for (int i = 0; i < before.size(); i++) {
                        if (!before.get(i).equals(after.get(i))) {
                            wrong++;
                            kinds.merge(before.get(i).getBlock() + " / " + after.get(i).getBlock(), 1, Integer::sum);
                        }
                    }
                    helper.assertTrue(wrong == 0, wrong + " blocks were not put back: " + kinds);
                    log("house reset: all " + before.size() + " blocks are back");
                    helper.assertTrue(server.variable(id, null, "global.smoke_house").isEmpty(), "The flag was not cleared");
                    helpers.forEach(net.minecraft.world.entity.Entity::discard);
                    leave(player);
                }
            }
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 2400, skyAccess = true, batch = "finding")
    public static void buildingsFindFreeUnclaimedGround(GameTestHelper helper) {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos centre = new BlockPos(2408, 0, 1208);
        force(level, new BoundingBox(centre.getX() - 75, 0, centre.getZ() - 75, centre.getX() + 75, 0, centre.getZ() + 75));
        int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, centre.getX(), centre.getZ()) - 1;
        BoundingBox pond = new BoundingBox(centre.getX() + 10, ground, centre.getZ() - 40, centre.getX() + 14, ground, centre.getZ() + 40);
        BlockPos.betweenClosedStream(pond).forEach(pos -> level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2));
        BoundingBox house = new BoundingBox(centre.getX() - 40, ground + 1, centre.getZ() - 14, centre.getX() + 9, ground + 1, centre.getZ() - 12);
        BlockPos.betweenClosedStream(house).forEach(pos -> level.setBlock(pos, Blocks.OAK_PLANKS.defaultBlockState(), 2));
        for (int x = centre.getX() - 63; x <= centre.getX() + 63; x += 9) {
            for (int z = centre.getZ() - 63; z <= centre.getZ() + 63; z += 9) {
                BlockPos dip = new BlockPos(x, ground, z);
                if (!pond.inflatedBy(3).isInside(dip) && !house.isInside(dip.above())) {
                    level.setBlock(dip, Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(dip.below(), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        ClaimStore claims = ClaimStore.get(level.getServer());
        UUID owner = UUID.randomUUID();
        List<ChunkPos> claimed = new ArrayList<>();
        for (int x = 149; x <= 151; x++) {
            for (int z = 75; z <= 76; z++) {
                claimed.add(new ChunkPos(x, z));
            }
        }
        claimed.forEach(chunk -> claims.put(level.dimension().location(), chunk, new Claim(owner, owner, 0L, false)));
        BoundingBox area = new BoundingBox(centre.getX() - 65, ground - 2, centre.getZ() - 65, centre.getX() + 65, ground + 40, centre.getZ() + 65);
        List<BlockState> before = states(level, area);
        TbId id = TbId.parse("talkbox:smoke/found");
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Watcher"));
        player.setPos(centre.getX(), ground + 1, centre.getZ());
        join(player);
        BuildRequest request = new BuildRequest(id, TbId.parse(BLACKSMITH), null, new BuildSite.Find(60, 2, 2, 1, BuildSite.Side.NORTH), 4000, false,
                false, null);
        BuildControl.Outcome outcome = builds().start(request, OVERWORLD, vec(centre), false);
        helper.assertTrue(outcome.started() && job(id.toString()).state() == BuildJob.State.SEARCHING, outcome.message());
        AtomicInteger phase = new AtomicInteger();
        helper.succeedWhen(() -> {
            if (phase.get() == 0) {
                BuildJob job = job(id.toString());
                helper.assertTrue(built(job), "Still " + job.state() + " " + job.percent() + " " + job.blocked());
                StructureTemplate template = level.getStructureManager().get(ResourceLocation.parse(BLACKSMITH)).orElseThrow();
                BoundingBox box = template.getBoundingBox(new StructurePlaceSettings().setRotation(Rotation.values()[job.quarterTurns()]),
                        new BlockPos(job.x(), job.y(), job.z()));
                log("found " + box + " turned " + job.quarterTurns() + " on " + job.footing() + ", ground " + ground);
                helper.assertTrue(box.minY() == ground, "It stands at " + box.minY() + " and the ground is at " + ground);
                helper.assertTrue(!box.intersects(pond) && !box.intersects(house), "It was built into the pond or the house");
                helper.assertTrue(claimed.stream().noneMatch(chunk -> box.intersects(chunk.getMinBlockX(), chunk.getMinBlockZ(), chunk.getMaxBlockX(),
                        chunk.getMaxBlockZ())), "It was built on claimed land");
                helper.assertTrue(job.depth() == 1, "The foundation is " + job.depth() + " deep");
                Vec3 middle = builds().frame(player.getUUID(), id).map(frame -> frame.point(new Vec3(0, 0, 0),
                        com.craisinlord.talkbox.core.sequence.Anchor.Scale.BLOCKS)).orElse(null);
                helper.assertTrue(middle != null && Math.abs(middle.x() - (box.minX() + box.maxX() + 1) / 2.0) < 0.01
                        && Math.abs(middle.z() - (box.minZ() + box.maxZ() + 1) / 2.0) < 0.01, "A scene would look at " + middle);
                leave(player);
                builds().start(request, OVERWORLD, vec(centre.offset(40, 0, 40)), false);
                helper.assertTrue(builds().jobs().stream().filter(other -> other.id().equals(id)).count() == 1, "It was started twice");
                BuildControl.Outcome reset = builds().reset(id, OVERWORLD, vec(centre));
                helper.assertTrue(reset.started(), reset.message());
                phase.set(1);
            }
            helper.assertTrue(builds().jobs().stream().noneMatch(job -> job.id().equals(id)), "Still taking it back");
            List<BlockState> after = states(level, area);
            Map<String, Integer> kinds = new TreeMap<>();
            for (int i = 0; i < before.size(); i++) {
                if (!before.get(i).equals(after.get(i))) {
                    kinds.merge(before.get(i).getBlock() + " / " + after.get(i).getBlock(), 1, Integer::sum);
                }
            }
            helper.assertTrue(kinds.isEmpty(), "Not put back: " + kinds);
            claimed.forEach(chunk -> claims.remove(level.dimension().location(), chunk));
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1600, skyAccess = true, batch = "claims")
    public static void buildsWaitWhileTheirLandIsClaimed(GameTestHelper helper) {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(2800, 150, 1200);
        force(level, new BoundingBox(2790, 150, 1190, 2840, 180, 1240));
        ClaimStore claims = ClaimStore.get(level.getServer());
        ChunkPos chunk = new ChunkPos(origin);
        UUID owner = UUID.randomUUID();
        TeamStore teams = TeamStore.get(level.getServer());
        Team team = teams.teamOf(owner, "SmokeOwner", 0xFFFFFF, 0L);
        List<Lands.Chunk> land = List.of(new Lands.Chunk(chunk.x, chunk.z));
        claims.put(level.dimension().location(), chunk, new Claim(TeamStore.SERVER, owner, 0L, false));
        helper.assertTrue(!Lands.GLOBAL.claimed(OVERWORLD, chunk.x, chunk.z), "A server claim should not stop builds");
        claims.put(level.dimension().location(), chunk, new Claim(team.id(), owner, 0L, false));
        helper.assertTrue(Lands.GLOBAL.closedTo(null, OVERWORLD, land) && Lands.GLOBAL.closedTo(UUID.randomUUID(), OVERWORLD, land),
                "Strangers can build on the claim");
        helper.assertTrue(!Lands.GLOBAL.closedTo(owner, OVERWORLD, land), "The owner can't build on their own claim");
        TbId id = TbId.parse("talkbox:smoke/claimed");
        BuildRequest request = new BuildRequest(id, TbId.parse(BLACKSMITH), null, new BuildSite.At(origin.getX(), origin.getY(), origin.getZ(), 0, null),
                4000, false, false, null);
        List<BlockState> before = states(level, new BoundingBox(2790, 150, 1190, 2840, 180, 1240));
        builds().start(request, OVERWORLD, vec(origin), false);
        AtomicInteger phase = new AtomicInteger();
        helper.runAfterDelay(60, () -> {
            BuildJob job = job(id.toString());
            helper.assertTrue(!job.blocked().isEmpty() && job.status().state() == BuildStatus.State.BLOCKED, "It is not waiting: " + job.status());
            helper.assertTrue(before.equals(states(level, new BoundingBox(2790, 150, 1190, 2840, 180, 1240))), "It changed claimed land");
            claims.remove(level.dimension().location(), chunk);
            phase.set(1);
        });
        helper.succeedWhen(() -> helper.assertTrue(phase.get() == 1 && built(job(id.toString())), "Not built yet"));
    }

    @GameTest(template = ARENA, timeoutTicks = 1600, skyAccess = true, batch = "villagesite")
    public static void villagesGrowWithoutTouchingTheirHouses(GameTestHelper helper) throws IOException {
        if (missing(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        load(level, FOUNTAIN, Path.of(System.getProperty("talkbox.smokePack", "."), "kubejs", "data")
                .resolve("integrated_villages/structure/oasis_village/fountain/oasis_village_fountain.nbt"));
        Structure oasis = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse("integrated_villages:oasis_village"));
        PoolElementStructurePiece fountain = generate(helper, oasis, 600);
        BlockPos middle = fountain.getBoundingBox().getCenter();
        StructureStart start = level.structureManager().startsForStructure(new ChunkPos(middle), structure -> structure == oasis).getFirst();
        BoundingBox around = start.getBoundingBox();
        force(level, new BoundingBox(around.minX() - 40, 0, around.minZ() - 40, around.maxX() + 40, 0, around.maxZ() + 40));
        TbId id = TbId.parse("talkbox:smoke/growth");
        for (int i = 0; i < 2; i++) {
            BuildRequest request = new BuildRequest(TbId.parse(id + "" + i), TbId.parse(BLACKSMITH), null, BuildSite.Find.DEFAULT, 4000, false, false, null);
            BuildControl.Outcome outcome = builds().start(request, OVERWORLD, vec(middle), false);
            helper.assertTrue(outcome.started(), outcome.message());
        }
        helper.succeedWhen(() -> {
            List<BoundingBox> boxes = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                BuildJob job = job(id + "" + i);
                helper.assertTrue(built(job), "Still " + job.state() + " " + job.blocked());
                helper.assertTrue(job.village() != null, "It belongs to no village");
                boxes.add(level.getStructureManager().get(ResourceLocation.parse(BLACKSMITH)).orElseThrow().getBoundingBox(new StructurePlaceSettings()
                        .setRotation(Rotation.values()[job.quarterTurns()]), new BlockPos(job.x(), job.y(), job.z())));
            }
            log("village " + around + " grew " + boxes);
            helper.assertTrue(!boxes.get(0).intersects(boxes.get(1)), "The two buildings overlap");
            helper.assertTrue(start.getPieces().stream().noneMatch(piece -> boxes.stream().anyMatch(piece.getBoundingBox()::intersects)),
                    "A building overlaps a village piece");
        });
    }

    private static boolean built(BuildJob job) {
        return job.state() == BuildJob.State.DONE || job.state() == BuildJob.State.FINISHED;
    }

    private static String scene(String action) {
        return "{\"format\":1,\"tracks\":{\"main\":[{\"type\":\"run_actions\",\"actions\":[" + action + "]}]}}";
    }

    private static List<BlockState> states(ServerLevel level, BoundingBox box) {
        return BlockPos.betweenClosedStream(box).map(level::getBlockState).toList();
    }

    private static long wet(ServerLevel level, List<BlockPos> spots) {
        return spots.stream().filter(pos -> level.getFluidState(pos).getType().isSame(Fluids.WATER)).count();
    }

    private static boolean startQuest(TalkboxServer server, UUID player, TbId quest) {
        log("quest start: " + server.commands().quest(player, quest, "start"));
        return true;
    }

    private static void stand(ServerPlayer player, PoolElementStructurePiece piece) {
        BlockPos middle = piece.getBoundingBox().getCenter();
        player.setPos(middle.getX(), middle.getY() + 8, middle.getZ());
    }

    private static void join(ServerPlayer player) {
        Talkbox.runtime().platform().orElseThrow().beginJoin(player);
        RunningServer.get().orElseThrow().onPlayerJoin(player.getUUID());
    }

    private static boolean joined(ServerPlayer player) {
        TalkboxServer server = RunningServer.get().orElseThrow();
        if (!server.isReady(player.getUUID())) {
            server.onPayload(player.getUUID(), FrameCodec.standard().encodeServerbound(ClientReady.current()));
        }
        return server.isReady(player.getUUID()) && server.setVariable(player.getUUID(), null, "player.joined", Value.of(true));
    }

    private static void leave(ServerPlayer player) {
        RunningServer.get().orElseThrow().onPlayerLeave(player.getUUID());
        Talkbox.runtime().platform().orElseThrow().endJoin(player);
    }

    private static BuildStage.Progress run(BuildStage stage, BuildJob job, int blocks) {
        BuildStage.Progress progress = stage.advance(job, blocks);
        job.progress(progress.cursor(), progress.total());
        return progress;
    }

    private static boolean missing(GameTestHelper helper) {
        if (ModList.get().isLoaded("integrated_villages")) {
            return false;
        }
        log("Integrated Villages is not installed, skipped");
        helper.succeed();
        return true;
    }

    private static PoolElementStructurePiece generate(GameTestHelper helper, Structure village, int chunk) {
        ServerLevel level = helper.getLevel();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        for (int attempt = 0; attempt < 40; attempt++) {
            ChunkPos origin = new ChunkPos(chunk + attempt, 200);
            StructureStart start = village.generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
                    level.getStructureManager(), level.getSeed(), origin, 0, level, biome -> true);
            if (!start.isValid()) {
                continue;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (TbId.parse(FOUNTAIN).equals(McPieces.templateOf(piece))) {
                    log("village at " + origin + " after " + (attempt + 1) + " tries with " + start.getPieces().size() + " pieces");
                    place(level, village, start, origin);
                    return (PoolElementStructurePiece) piece;
                }
            }
        }
        helper.fail("No oasis village with a fountain was generated");
        return null;
    }

    private static void place(ServerLevel level, Structure village, StructureStart start, ChunkPos origin) {
        BoundingBox box = start.getBoundingBox();
        force(level, box);
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                level.getChunk(cx, cz).addReferenceForStructure(village, origin.toLong());
                ChunkPos pos = new ChunkPos(cx, cz);
                start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random, new BoundingBox(pos.getMinBlockX(),
                        level.getMinBuildHeight(), pos.getMinBlockZ(), pos.getMaxBlockX(), level.getMaxBuildHeight(), pos.getMaxBlockZ()), pos);
            }
        }
        level.getChunk(origin.x, origin.z).setStartForStructure(village, start);
    }

    private static void force(ServerLevel level, BoundingBox box) {
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) {
            for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
    }

    private static void load(ServerLevel level, String id, Path file) throws IOException {
        CompoundTag saved = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        level.getStructureManager().getOrCreate(ResourceLocation.parse(id)).load(level.holderLookup(Registries.BLOCK), saved);
    }

    private static List<BlockPos> water(ServerLevel level, TbId id, BlockPos origin, Rotation rotation) {
        StructureTemplate template = level.getStructureManager().get(ResourceLocation.parse(id.toString())).orElseThrow();
        return template.filterBlocks(origin, new StructurePlaceSettings().setRotation(rotation), Blocks.WATER).stream()
                .map(StructureTemplate.StructureBlockInfo::pos).toList();
    }

    private static BuildBridge builds() {
        return RunningServer.get().orElseThrow().builds();
    }

    private static BuildJob job(String id) {
        return builds().jobs().stream().filter(job -> job.id().toString().equals(id)).findFirst()
                .orElseThrow(() -> new GameTestAssertException("There is no build " + id));
    }

    private static Vec3 vec(BlockPos pos) {
        return new Vec3(pos.getX(), pos.getY(), pos.getZ());
    }

    private static void log(String message) {
        Talkbox.LOGGER.info("build smoke: {}", message);
    }
}
