package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class AssemblySmokeTests {
    private static final String ARENA = "smoke";
    private static final String CARGO = "integrated_villages:airship_village/ship/airship_village_cargo";
    private static final BlockPos BASE = new BlockPos(-200, 110, -200);

    private static final java.util.Map<java.util.UUID, String> TRACE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, String> KINDS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, Vec3> LAST = new java.util.concurrent.ConcurrentHashMap<>();

    private AssemblySmokeTests() {}

    @GameTest(template = ARENA, timeoutTicks = 900, skyAccess = true)
    public static void airshipVillageShipsLiftOff(GameTestHelper helper) {
        if (!ModList.get().isLoaded("integrated_villages")) {
            log("assembly: Integrated Villages is not installed, skipped");
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        Optional<StructureTemplate> template = level.getStructureManager().get(ResourceLocation.parse(CARGO));
        helper.assertTrue(template.isPresent(), "The airship cargo template is missing");
        Rotation rotation = Rotation.CLOCKWISE_90;
        StructurePoolElement element = StructurePoolElement.single(CARGO).apply(StructureTemplatePool.Projection.RIGID);
        BoundingBox box = element.getBoundingBox(level.getStructureManager(), BASE, rotation);
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) {
            for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        long placing = System.nanoTime();
        template.get().placeInWorld(level, BASE, BASE, new StructurePlaceSettings().setRotation(rotation), level.random, 2);
        log("assembly: placed " + CARGO + " in " + (System.nanoTime() - placing) / 1_000_000 + " ms, box " + box);
        PoolElementStructurePiece piece = new PoolElementStructurePiece(level.getStructureManager(), element, BASE, 0, rotation, box,
                LiquidSettings.IGNORE_WATERLOGGING);
        List<BlockPos> blocks = ShipAssembly.blocks(level, piece, TbId.parse(CARGO)).orElseThrow();
        helper.assertTrue(blocks.size() > 10_000, "Too few airship blocks were found: " + blocks.size());
        BlockPos sample = blocks.get(blocks.size() / 2);
        String name = "airship_cargo_smoke";
        Moorings moorings = new Moorings(ship -> false);
        long assembling = System.nanoTime();
        AbilityHooks.Assembly result = ShipAssembly.assemble(level, piece, name, moorings);
        log("assembly: " + result.message() + " in " + (System.nanoTime() - assembling) / 1_000_000 + " ms");
        helper.assertTrue(result.done(), "Assembly failed: " + result.message());
        helper.assertTrue(level.getBlockState(sample).isAir(), "The blocks were left in the world");
        AbilityHooks.Assembly again = ShipAssembly.assemble(level, piece, name, moorings);
        helper.assertFalse(again.done(), "A second ship took the same name");
        ServerSubLevel ship = ShipIndex.named(level, name).orElseThrow();
        helper.assertTrue(Moorings.data(level).ships.contains(ship.getUniqueId()), "The ship was not moored");
        AtomicInteger ticks = new AtomicInteger();
        AtomicInteger phase = new AtomicInteger();
        AtomicReference<Vec3> start = new AtomicReference<>();
        helper.succeedWhen(() -> {
            int t = ticks.incrementAndGet();
            Vec3 now = ShipIndex.position(ship);
            if (start.get() == null) {
                start.set(now);
            }
            if (t % 20 == 0) {
                log("assembly: t=" + t + " phase " + phase.get() + " drift " + now.subtract(start.get()));
            }
            if (phase.get() == 0) {
                helper.assertTrue(t > 80, "Watching the moored ship");
                helper.assertTrue(now.distanceTo(start.get()) < 0.5, "The moored ship drifted: " + now.subtract(start.get()));
                helper.assertTrue(moorings.unmoor(level, ship), "The ship could not be unmoored");
                phase.set(1);
                ticks.set(0);
                start.set(now);
                helper.fail("Unmoored now");
            }
            helper.assertTrue(start.get().y - now.y > 1, "The unmoored ship has not sunk yet");
            log("assembly: unmoored ship sank " + (start.get().y - now.y) + " in " + t + " ticks");
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null && !ship.isRemoved()) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 1400, skyAccess = true)
    public static void airshipVillagesLiftOffByThemselves(GameTestHelper helper) {
        if (!ModList.get().isLoaded("integrated_villages")) {
            log("lift-off: Integrated Villages is not installed, skipped");
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        Structure village = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(AutoAssembly.VILLAGE);
        helper.assertTrue(village != null, "The airship village structure is missing");
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        ChunkPos origin = new ChunkPos(-40, -40);
        StructureStart start = village.generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
                level.getStructureManager(), level.getSeed(), origin, 0, level, biome -> true);
        helper.assertTrue(start.isValid(), "No airship village could start at " + origin);
        BoundingBox box = start.getBoundingBox();
        log("lift-off: village box " + box + " with " + start.getPieces().size() + " pieces");
        int ships = 0;
        for (StructurePiece piece : start.getPieces()) {
            TbId template = com.craisinlord.talkbox.mc.server.McPieces.templateOf(piece);
            if (template != null && AutoAssembly.SHIPS.matches(template)) {
                ships++;
            }
        }
        helper.assertTrue(ships > 0, "The village has no ships");
        java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
        for (StructurePiece piece : start.getPieces()) {
            TbId template = com.craisinlord.talkbox.mc.server.McPieces.templateOf(piece);
            kinds.merge(String.valueOf(template) + " " + piece.getBoundingBox().getXSpan() + "x" + piece.getBoundingBox().getYSpan() + "x" + piece.getBoundingBox().getZSpan(), 1, Integer::sum);
        }
        kinds.forEach((kind, count) -> log("pieces: " + count + " x " + kind));
        long placing = System.nanoTime();
        for (int cx = (box.minX() >> 4) - 10; cx <= (box.maxX() >> 4) + 10; cx++) {
            for (int cz = (box.minZ() >> 4) - 10; cz <= (box.maxZ() >> 4) + 10; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                chunk.addReferenceForStructure(village, origin.toLong());
                ChunkPos pos = new ChunkPos(cx, cz);
                start.placeInChunk(level, level.structureManager(), generator, level.random,
                        new BoundingBox(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(), pos.getMaxBlockX(), level.getMaxBuildHeight(), pos.getMaxBlockZ()), pos);
            }
        }
        level.getChunk(origin.x, origin.z).setStartForStructure(village, start);
        log("lift-off: placed " + ships + " ships in " + (System.nanoTime() - placing) / 1_000_000 + " ms");
        AutoAssembly auto = new AutoAssembly(new Moorings(ship -> false));
        long assembling = System.nanoTime();
        Optional<AbilityHooks.Assembly> result = auto.near(level, origin);
        helper.assertTrue(result.isPresent() && result.get().done(), "The village did not lift off: " + result);
        log("lift-off: " + result.get().message() + " in " + (System.nanoTime() - assembling) / 1_000_000 + " ms");
        Optional<AbilityHooks.Assembly> again = auto.near(level, origin);
        helper.assertTrue(again.isEmpty(), "The village lifted off twice: " + again);
        String name = AutoAssembly.name(origin);
        ServerSubLevel ship = ShipIndex.named(level, name).orElse(null);
        helper.assertTrue(ship != null, "No ship called " + name);
        List<ServerSubLevel> fleet = new java.util.ArrayList<>();
        for (ServerSubLevel any : ShipIndex.ships(level)) {
            if (name.equals(Moorings.data(level).fleets.get(any.getUniqueId()))) {
                fleet.add(any);
            }
        }
        log("lift-off: fleet " + name + " has " + fleet.size() + " ships: " + fleet.stream().map(ServerSubLevel::getName).toList());
        helper.assertTrue(fleet.size() == ships, "The fleet has " + fleet.size() + " ships, not " + ships);
        for (ServerSubLevel member : fleet) {
            helper.assertTrue(Moorings.data(level).ships.contains(member.getUniqueId()), member.getName() + " is not moored");
        }
        java.util.Map<String, Integer> left = new java.util.TreeMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                left.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1, Integer::sum);
            }
        }
        left.forEach((kind, count) -> log("left behind: " + count + " x " + kind));
        helper.assertTrue(left.isEmpty(), "Blocks were left behind: " + left);
        java.util.Map<String, Integer> things = new java.util.TreeMap<>();
        for (net.minecraft.world.entity.Entity entity : level.getEntities((net.minecraft.world.entity.Entity) null, AABB.of(box), entity -> !(entity instanceof net.minecraft.world.entity.item.ItemEntity))) {
            things.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), 1, Integer::sum);
        }
        things.forEach((kind, count) -> log("entities in the old spot: " + count + " x " + kind));
        helper.assertTrue(things.isEmpty(), "Entities were left behind: " + things);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, AABB.of(box)).forEach(item -> log("dropped during placement: " + item.getItem()));
        java.util.Map<java.util.UUID, Vec3> offsets = new java.util.HashMap<>();
        for (ServerSubLevel member : fleet) {
            offsets.put(member.getUniqueId(), slot(ship, member));
        }
        Vec3 middle = Vec3.atCenterOf(box.getCenter());
        AABB hull = ShipIndex.worldBox(ship);
        log("lift-off: flying the fleet leader " + name + " out, hull " + hull);
        ServerSubLevel mason = fleet.stream().filter(member -> member.getName().startsWith("mason")).findFirst().orElseThrow();
        AABB masonHull = ShipIndex.worldBox(mason);
        BlockPos pillar = BlockPos.containing(masonHull.getCenter().x, masonHull.minY - 4, masonHull.maxZ + 14);
        int pillarTop = (int) Math.floor(masonHull.minY) + 12;
        for (BlockPos at : BlockPos.betweenClosed(pillar.getX() - 2, pillar.getY(), pillar.getZ() - 2, pillar.getX() + 2, pillarTop, pillar.getZ() + 2)) {
            level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        }
        log("lift-off: a stone pillar up to y=" + pillarTop + " stands in the path of " + mason.getName() + " (bottom " + masonHull.minY + ") at " + pillar);
        AtomicReference<Double> masonOver = new AtomicReference<>(Double.NEGATIVE_INFINITY);
        AtomicReference<Double> leaderTop = new AtomicReference<>(ShipIndex.position(ship).y);
        double leaderStart = ShipIndex.position(ship).y;
        com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity captain = com.craisinlord.talkbox.mc.registry.TalkboxObjects.npcEntityType().create(level);
        captain.moveTo(middle.x, hull.maxY + 1, middle.z, 0f, 0f);
        level.addFreshEntity(captain);
        Vec3 target = new Vec3(hull.getCenter().x, hull.minY + 10, hull.getCenter().z + 60);
        log("lift-off: leader route clear " + ShipPilots.clearBottom(level, ship, target) + ", keel " + ShipPilots.keel(ship) + ", start y " + leaderStart + ", target y " + target.y);
        helper.assertTrue(com.craisinlord.talkbox.mc.ability.AbilityStage.pilot(captain, target,
                new com.craisinlord.talkbox.core.ship.PilotOrder(ship.getName(), 6, 1, Double.NaN, false), false), "The captain did not take the ship");
        int counted = 0;
        java.util.Set<java.util.UUID> before = new java.util.HashSet<>();
        for (ServerSubLevel member : fleet) {
            for (net.minecraft.world.entity.LivingEntity resident : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, reach(member), entity -> entity.getType().is(Overboard.RESIDENTS))) {
                before.add(resident.getUUID());
                KINDS.put(resident.getUUID(), resident.getType() + " at " + resident.position());
                counted++;
            }
        }
        log("lift-off: residents aboard before the flight: " + counted);
        helper.assertTrue(counted >= 55, "Only " + counted + " residents went aboard");
        AtomicInteger aboardAtStart = new AtomicInteger(counted);
        AtomicInteger ticks = new AtomicInteger();
        AtomicReference<Double> worst = new AtomicReference<>(0.0);
        AtomicReference<Double> drift = new AtomicReference<>(0.0);
        helper.succeedWhen(() -> {
            int t = ticks.incrementAndGet();
            for (java.util.UUID id : before) {
                net.minecraft.world.entity.Entity seen = level.getEntity(id);
                if (seen != null) {
                    TRACE.put(id, t + " " + seen.position() + " hp " + (seen instanceof net.minecraft.world.entity.LivingEntity l ? l.getHealth() : 0) + " alive " + seen.isAlive() + " removal " + seen.getRemovalReason()
                            + " target " + (seen instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() != null ? mob.getTarget().getType() : "-")
                            + " last damage " + (seen instanceof net.minecraft.world.entity.LivingEntity l2 && l2.getLastDamageSource() != null ? l2.getLastDamageSource().getMsgId() : "-"));
                } else if (TRACE.containsKey(id) && !TRACE.get(id).startsWith("GONE")) {
                    log("lift-off: t=" + t + " " + KINDS.get(id) + " vanished, last seen " + TRACE.get(id));
                    TRACE.put(id, "GONE");
                }
            }
            AABB masonNow = ShipIndex.worldBox(mason);
            if (masonNow.inflate(2, 0, 2).intersects(new AABB(pillar.getX() - 2, -1000, pillar.getZ() - 2, pillar.getX() + 3, 1000, pillar.getZ() + 3))) {
                masonOver.set(masonOver.get() == Double.NEGATIVE_INFINITY ? masonNow.minY : Math.min(masonOver.get(), masonNow.minY));
            }
            leaderTop.set(Math.max(leaderTop.get(), ShipIndex.position(ship).y));
            for (ServerSubLevel member : fleet) {
                worst.set(Math.max(worst.get(), tilt(member)));
                drift.set(Math.max(drift.get(), slot(ship, member).distanceTo(offsets.get(member.getUniqueId()))));
            }
            if (t % 40 == 1) {
                int inPlot = 0;
                int inWorld = 0;
                java.util.Set<java.util.UUID> seen = new java.util.HashSet<>();
                for (net.minecraft.world.entity.npc.Villager villager : level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, AABB.of(box).inflate(400, 200, 400))) {
                    seen.add(villager.getUUID());
                    LAST.put(villager.getUUID(), villager.position());
                    if (aboard(level, villager.position())) {
                        inPlot++;
                    } else {
                        inWorld++;
                    }
                }
                for (java.util.Map.Entry<java.util.UUID, Vec3> gone : LAST.entrySet()) {
                    if (!seen.contains(gone.getKey())) {
                        net.minecraft.world.entity.Entity lost = level.getEntity(gone.getKey());
                        log("lift-off: t=" + t + " villager missing, last at " + gone.getValue() + ", now " + (lost == null ? "gone" : lost.position() + " alive " + lost.isAlive() + " removal " + lost.getRemovalReason()));
                    }
                }
                StringBuilder now = new StringBuilder();
                for (ServerSubLevel member : fleet) {
                    now.append(" ").append(member.getName()).append("=").append(Math.round(slot(ship, member).distanceTo(offsets.get(member.getUniqueId())) * 100) / 100.0);
                }
                log("lift-off: t=" + t + " drift now" + now);
                StringBuilder all = new StringBuilder();
                for (ServerSubLevel any : ShipIndex.ships(level)) {
                    all.append(" [").append(any.getName()).append(" at ").append(BlockPos.containing(ShipIndex.position(any))).append("]");
                }
                log("lift-off: t=" + t + " ships:" + all);
                log("lift-off: t=" + t + " villagers aboard " + inPlot + ", in the world " + inWorld + ", worst lean " + Math.round(worst.get() * 10) / 10.0
                        + ", worst drift " + Math.round(drift.get() * 100) / 100.0);
            }
            helper.assertTrue(AbilityHooks.ships().flatMap(hook -> hook.arrived(captain, target)).orElse(false), "Not there yet");
            helper.assertTrue(t % 20 == 0, "Not a logging tick");
            log("lift-off: arrived after " + t + " ticks, worst lean " + worst.get() + ", worst drift " + drift.get());
            helper.assertTrue(worst.get() < 8, "A ship leaned " + worst.get() + " degrees on the way out");
            for (ServerSubLevel member : fleet) {
                Vec3 off = slot(ship, member).subtract(offsets.get(member.getUniqueId()));
                double flat = Math.hypot(off.x, off.z);
                helper.assertTrue(flat < 4.5 && off.y > -4.5 && (member == mason || off.y < 4.5), member.getName() + " is out of place by " + off);
            }
            log("lift-off: settled; mason lowest over the pillar " + masonOver.get() + " (pillar top " + pillarTop + "), leader rose " + (leaderTop.get() - leaderStart));
            helper.assertTrue(masonOver.get() > pillarTop, "The mason ship went through the pillar, lowest " + masonOver.get());
            helper.assertTrue(level.getBlockState(pillar.atY(pillarTop)).is(net.minecraft.world.level.block.Blocks.STONE), "The pillar was knocked over");
            helper.assertTrue(leaderTop.get() - leaderStart < 13, "The leader climbed for the mason's pillar: " + (leaderTop.get() - leaderStart));
            int residents = 0;
            for (ServerSubLevel member : fleet) {
                residents += level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, reach(member),
                        entity -> entity.isAlive() && entity.getType().is(Overboard.RESIDENTS)).size();
            }
            long fell = level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, AABB.of(box).inflate(150, 150, 150),
                    villager -> !aboard(level, villager.position())).size();
            for (java.util.UUID id : before) {
                net.minecraft.world.entity.Entity lost = level.getEntity(id);
                if (lost == null || !lost.isAlive() || !aboard(level, lost.position())) {
                    log("lift-off: resident missing " + (lost == null ? KINDS.get(id) + " gone" : lost.getType() + " at " + lost.position() + " alive " + lost.isAlive() + " removal " + lost.getRemovalReason()
                            + (lost instanceof net.minecraft.world.entity.LivingEntity living && living.getLastDamageSource() != null ? " killed by " + living.getLastDamageSource().getMsgId() : "")));
                }
            }
            log("lift-off: residents aboard after the flight: " + residents + ", villagers left in the world: " + fell);
            helper.assertTrue(residents >= aboardAtStart.get(), "Only " + residents + " of " + aboardAtStart.get() + " residents rode along");
            helper.assertTrue(fell == 0, fell + " villagers were left in the world");
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 900, skyAccess = true)
    public static void bigShipsFlyLevel(GameTestHelper helper) {
        if (!ModList.get().isLoaded("integrated_villages")) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos base = new BlockPos(-200, 110, -700);
        StructurePoolElement element = StructurePoolElement.single(CARGO).apply(StructureTemplatePool.Projection.RIGID);
        BoundingBox box = element.getBoundingBox(level.getStructureManager(), base, Rotation.NONE);
        for (int cx = (box.minX() >> 4) - 2; cx <= (box.maxX() >> 4) + 6; cx++) {
            for (int cz = (box.minZ() >> 4) - 2; cz <= (box.maxZ() >> 4) + 2; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        level.getStructureManager().get(ResourceLocation.parse(CARGO)).orElseThrow()
                .placeInWorld(level, base, base, new StructurePlaceSettings(), level.random, 2);
        int jigsaws = clearJigsaws(level, box);
        log("lean: cleared " + jigsaws + " jigsaw blocks");
        PoolElementStructurePiece piece = new PoolElementStructurePiece(level.getStructureManager(), element, base, 0, Rotation.NONE, box,
                LiquidSettings.IGNORE_WATERLOGGING);
        String name = "lone_cargo_smoke";
        AbilityHooks.Assembly result = ShipAssembly.assemble(level, piece, name, new Moorings(ship -> false));
        helper.assertTrue(result.done(), result.message());
        ServerSubLevel ship = ShipIndex.named(level, name).orElseThrow();
        Moorings.data(level).ships.remove(ship.getUniqueId());
        AABB hull = ShipIndex.worldBox(ship);
        com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity captain = com.craisinlord.talkbox.mc.registry.TalkboxObjects.npcEntityType().create(level);
        captain.moveTo(hull.getCenter().x, hull.maxY + 1, hull.getCenter().z, 0f, 0f);
        level.addFreshEntity(captain);
        ShipPilots pilots = new ShipPilots(null);
        Vec3 target = new Vec3(hull.getCenter().x + 40, hull.minY, hull.getCenter().z);
        helper.assertTrue(pilots.pilot(captain, target, new com.craisinlord.talkbox.core.ship.PilotOrder(name, 5, 1, Double.NaN, false), false), "No pilot");
        AtomicInteger ticks = new AtomicInteger();
        AtomicReference<Double> worst = new AtomicReference<>(0.0);
        helper.succeedWhen(() -> {
            int t = ticks.incrementAndGet();
            pilots.tick(level.getServer());
            double tilt = tilt(ship);
            if (t > 20) {
                worst.set(Math.max(worst.get(), tilt));
            }
            if (t % 20 == 0) {
                log("lean: t=" + t + " at " + ShipIndex.position(ship).subtract(hull.getCenter()) + " tilted " + Math.round(tilt * 10) / 10.0
                        + " spin " + new Vec3(dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getAngularVelocity().x(),
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getAngularVelocity().y(),
                        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getAngularVelocity().z()));
            }
            helper.assertTrue(t > 400, "Flying");
            log("lean: worst " + worst.get() + " degrees, arrived " + pilots.arrived(captain, target));
            helper.assertTrue(worst.get() < 5, "The ship leaned " + worst.get() + " degrees");
            AABB now = ShipIndex.worldBox(ship);
            helper.assertTrue(Math.abs(now.minY - target.y) < 2, "The ship bottom is at " + now.minY + ", not " + target.y);
            helper.assertTrue(pilots.arrived(captain, target).orElse(false), "The ship did not arrive");
        });
    }

    private static int clearJigsaws(ServerLevel level, BoundingBox box) {
        int cleared = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.JIGSAW)) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                cleared++;
            }
        }
        return cleared;
    }

    private static Vec3 slot(ServerSubLevel leader, ServerSubLevel member) {
        return ShipIndex.position(member).subtract(ShipIndex.position(leader));
    }

    private static boolean aboard(ServerLevel level, Vec3 pos) {
        return ShipIndex.ships(level).stream().anyMatch(ship -> reach(ship).contains(pos));
    }

    private static AABB reach(ServerSubLevel ship) {
        AABB plot = ShipIndex.plotBox(ship);
        return new AABB(plot.minX - 2, plot.minY - 100, plot.minZ - 2, plot.maxX + 2, plot.maxY + 4, plot.maxZ + 2);
    }

    private static double tilt(ServerSubLevel ship) {
        org.joml.Vector3d up = ship.logicalPose().transformNormal(new org.joml.Vector3d(0, 1, 0), new org.joml.Vector3d());
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, up.y))));
    }

    private static void log(String message) {
        System.out.println("SHIPSMOKE " + message);
    }
}
