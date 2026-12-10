package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.craisinlord.talkbox.mc.server.McPieces;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "talkbox", value = Dist.CLIENT)
public final class AirshipClientSmoke {
    private static final boolean ENABLED = Boolean.getBoolean("talkbox.airshipSmoke");
    private static final String WORLD = "talkbox-airship";
    private static final ChunkPos ORIGIN = new ChunkPos(8, 8);
    private static final int SETTLE_TICKS = 60;
    private static final int RENDER_TICKS = 100;
    private static final int LIFT_TIMEOUT = 20 * 90;
    private static final int FLIGHT_TICKS = 20 * 12;

    private enum Stage { TITLE, LOADING, SETTLING, PLACED, BEFORE, LIFTING, LIFTED, DECK, FLYING, DONE }

    private static Stage stage = Stage.TITLE;
    private static int ticks;
    private static final AtomicReference<StructureStart> START = new AtomicReference<>();
    private static final AtomicReference<String> CAPTAIN_SHIP = new AtomicReference<>();
    private static final java.util.Map<java.util.UUID, Vec3> STARTS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final AtomicReference<Vec3> LEADER_START = new AtomicReference<>();
    private static int shipsWanted;

    private AirshipClientSmoke() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == Stage.DONE) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ticks++;
        try {
            advance(minecraft);
        } catch (RuntimeException | LinkageError e) {
            e.printStackTrace(System.out);
            log("stopped at " + stage + ": " + e);
            stage = Stage.DONE;
        }
    }

    private static void advance(Minecraft minecraft) {
        MinecraftServer server = minecraft.getSingleplayerServer();
        switch (stage) {
            case TITLE -> {
                if (minecraft.getOverlay() == null && minecraft.screen instanceof TitleScreen) {
                    createWorld(minecraft);
                    next(Stage.LOADING);
                }
            }
            case LOADING -> {
                if (minecraft.player != null && minecraft.level != null && server != null) {
                    next(Stage.SETTLING);
                }
            }
            case SETTLING -> {
                if (minecraft.screen != null) {
                    minecraft.setScreen(null);
                }
                if (ticks >= SETTLE_TICKS) {
                    server.execute(() -> place(server));
                    next(Stage.PLACED);
                }
            }
            case PLACED -> {
                if (START.get() != null && ticks == RENDER_TICKS - 10) {
                    minecraft.options.hideGui = true;
                }
                if (START.get() != null && ticks >= RENDER_TICKS) {
                    shot(minecraft, "airship-1-village-as-blocks");
                    server.execute(() -> register(server));
                    next(Stage.BEFORE);
                }
            }
            case BEFORE -> {
                if (ticks >= 5) {
                    next(Stage.LIFTING);
                }
            }
            case LIFTING -> {
                int ships = (int) ShipIndex.ships(server.overworld()).stream()
                        .filter(ship -> AutoAssembly.name(ORIGIN).equals(Moorings.data(server.overworld()).fleets.get(ship.getUniqueId()))).count();
                if (ticks % 40 == 0) {
                    log("ships lifted off: " + ships + " of " + shipsWanted);
                }
                if (ships >= shipsWanted || ticks >= LIFT_TIMEOUT) {
                    log("lift-off finished with " + ships + " ships after " + ticks / 20 + " s");
                    next(Stage.LIFTED);
                }
            }
            case LIFTED -> {
                if (ticks == 40) {
                    shot(minecraft, "airship-2-ships-lifted-off");
                    server.execute(() -> deck(server));
                }
                if (ticks >= 140) {
                    shot(minecraft, "airship-3-on-deck");
                    server.execute(() -> fly(server));
                    next(Stage.DECK);
                }
            }
            case DECK -> {
                server.execute(() -> follow(server));
                if (ticks >= 20 + FLIGHT_TICKS / 2) {
                    shot(minecraft, "airship-4-flying-6s");
                    next(Stage.FLYING);
                }
            }
            case FLYING -> {
                if (ticks % 40 == 0) {
                    server.execute(() -> tilt(server));
                }
                server.execute(() -> follow(server));
                if (ticks == FLIGHT_TICKS / 2) {
                    shot(minecraft, "airship-5-flying-12s");
                }
                if (ticks == FLIGHT_TICKS + FLIGHT_TICKS / 2) {
                    shot(minecraft, "airship-6-flying-24s");
                }
                if (ticks >= FLIGHT_TICKS * 3) {
                    shot(minecraft, "airship-7-flying-42s");
                    minecraft.options.hideGui = false;
                    log("done; the client stays open");
                    stage = Stage.DONE;
                }
            }
            default -> {
            }
        }
    }

    private static void place(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Structure village = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(AutoAssembly.VILLAGE);
        if (village == null) {
            log("Integrated Villages is not installed");
            stage = Stage.DONE;
            return;
        }
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        StructureStart start = village.generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
                level.getStructureManager(), level.getSeed(), ORIGIN, 0, level, biome -> true);
        if (!start.isValid()) {
            log("no airship village could start");
            stage = Stage.DONE;
            return;
        }
        BoundingBox box = start.getBoundingBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                ChunkPos pos = new ChunkPos(cx, cz);
                level.getChunk(cx, cz);
                start.placeInChunk(level, level.structureManager(), generator, level.random,
                        new BoundingBox(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(), pos.getMaxBlockX(), level.getMaxBuildHeight(), pos.getMaxBlockZ()), pos);
            }
        }
        for (StructurePiece piece : start.getPieces()) {
            TbId template = McPieces.templateOf(piece);
            if (template != null && AutoAssembly.SHIPS.matches(template)) {
                shipsWanted++;
            }
        }
        log("placed an airship village at " + box + " with " + shipsWanted + " ships");
        START.set(start);
        overview(server, 0);
    }

    private static void register(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Structure village = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(AutoAssembly.VILLAGE);
        StructureStart start = START.get();
        BoundingBox box = start.getBoundingBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                chunk.addReferenceForStructure(village, ORIGIN.toLong());
            }
        }
        level.getChunk(ORIGIN.x, ORIGIN.z).setStartForStructure(village, start);
        log("registered the village; Talkbox lifts off its ships now");
    }

    private static void overview(MinecraftServer server, double extra) {
        BoundingBox box = START.get().getBoundingBox();
        Vec3 center = Vec3.atCenterOf(box.getCenter());
        Vec3 eye = new Vec3(box.maxX() + 30 + extra, box.maxY() + 20, box.maxZ() + 30 + extra);
        look(server, eye, center);
    }

    private static void deck(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerSubLevel cargo = cargo(level);
        if (cargo == null) {
            log("no fleet leader to stand on");
            return;
        }
        AABB hull = ShipIndex.worldBox(cargo);
        Vec3 center = hull.getCenter();
        Vec3 deck = new Vec3(center.x, hull.maxY + 2, center.z);
        TalkboxNpcEntity captain = TalkboxObjects.npcEntityType().create(level);
        captain.moveTo(center.x, hull.maxY + 1, center.z, 0f, 0f);
        level.addFreshEntity(captain);
        CAPTAIN_SHIP.set(cargo.getName() + "|" + captain.getUUID());
        look(server, new Vec3(hull.minX - 6, hull.maxY - 4, hull.minZ - 6), center);
        log("fleet leader " + cargo.getName() + " hull " + hull + ", captain at " + captain.position() + ", deck " + deck);
    }

    private static void fly(MinecraftServer server) {
        ServerLevel level = server.overworld();
        String[] parts = CAPTAIN_SHIP.get() == null ? null : CAPTAIN_SHIP.get().split("\\|");
        if (parts == null) {
            return;
        }
        ServerSubLevel cargo = ShipIndex.named(level, parts[0]).orElse(null);
        if (!(level.getEntity(java.util.UUID.fromString(parts[1])) instanceof TalkboxNpcEntity captain) || cargo == null) {
            log("the captain or the cargo ship is gone");
            return;
        }
        AABB hull = ShipIndex.worldBox(cargo);
        Vec3 target = new Vec3(hull.getCenter().x + 70, hull.minY + 20, hull.getCenter().z - 30);
        String fleet = Moorings.data(level).fleets.get(cargo.getUniqueId());
        for (ServerSubLevel member : ShipIndex.ships(level)) {
            if (fleet != null && fleet.equals(Moorings.data(level).fleets.get(member.getUniqueId()))) {
                STARTS.put(member.getUniqueId(), ShipIndex.position(member).subtract(ShipIndex.position(cargo)));
            }
        }
        boolean took = AbilityStage.pilot(captain, target, new PilotOrder(cargo.getName(), 6, 1, Double.NaN, false), false);
        log("captain takes the " + cargo.getName() + " toward " + target + ": " + took);
    }

    private static void tilt(MinecraftServer server) {
        String held = CAPTAIN_SHIP.get();
        if (held == null) {
            return;
        }
        ShipIndex.named(server.overworld(), held.substring(0, held.indexOf('|'))).ifPresent(ship -> {
            org.joml.Vector3d up = ship.logicalPose().transformNormal(new org.joml.Vector3d(0, 1, 0), new org.joml.Vector3d());
            double degrees = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, up.y))));
            log("flown ship at " + ShipIndex.position(ship) + ", tilted " + Math.round(degrees) + " degrees, up " + up + ", box " + ShipIndex.worldBox(ship));
            ServerLevel level = server.overworld();
            String fleet = Moorings.data(level).fleets.get(ship.getUniqueId());
            for (ServerSubLevel member : ShipIndex.ships(level)) {
                if (fleet != null && fleet.equals(Moorings.data(level).fleets.get(member.getUniqueId()))) {
                    Vec3 offset = ShipIndex.position(member).subtract(ShipIndex.position(ship));
                    Vec3 start = STARTS.get(member.getUniqueId());
                    org.joml.Vector3d memberUp = member.logicalPose().transformNormal(new org.joml.Vector3d(0, 1, 0), new org.joml.Vector3d());
                    log("  " + member.getName() + " at " + net.minecraft.core.BlockPos.containing(ShipIndex.position(member)) + ", off its place by "
                            + (start == null ? "?" : String.format(java.util.Locale.ROOT, "%.1f", offset.distanceTo(start)))
                            + ", tilted " + Math.round(Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, memberUp.y)))))
                            + ", gap to leader " + gap(ShipIndex.worldBox(ship), ShipIndex.worldBox(member)));
                }
            }
        });
    }

    private static String gap(AABB one, AABB other) {
        double x = Math.max(0, Math.max(one.minX - other.maxX, other.minX - one.maxX));
        double y = Math.max(0, Math.max(one.minY - other.maxY, other.minY - one.maxY));
        double z = Math.max(0, Math.max(one.minZ - other.maxZ, other.minZ - one.maxZ));
        return String.format(java.util.Locale.ROOT, "%.1f/%.1f/%.1f", x, y, z);
    }

    private static ServerSubLevel cargo(ServerLevel level) {
        return ShipIndex.named(level, AutoAssembly.name(ORIGIN)).orElse(null);
    }

    private static void follow(MinecraftServer server) {
        ServerSubLevel leader = cargo(server.overworld());
        if (leader == null || START.get() == null) {
            return;
        }
        BoundingBox box = START.get().getBoundingBox();
        Vec3 moved = ShipIndex.position(leader).subtract(LEADER_START.get() == null ? ShipIndex.position(leader) : LEADER_START.get());
        if (LEADER_START.get() == null) {
            LEADER_START.set(ShipIndex.position(leader));
        }
        Vec3 center = Vec3.atCenterOf(box.getCenter()).add(moved);
        look(server, new Vec3(box.maxX() + 30, box.maxY() + 20, box.maxZ() + 30).add(moved), center);
    }

    private static void look(MinecraftServer server, Vec3 eye, Vec3 at) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        Vec3 d = at.subtract(eye);
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(server.overworld(), eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
        player.setYHeadRot(yaw);
    }

    private static void shot(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(),
                message -> log("screenshot " + name + ": " + message.getString()));
    }

    private static void createWorld(Minecraft minecraft) {
        Path saves = minecraft.gameDirectory.toPath().resolve("saves").resolve(WORLD);
        if (Files.exists(saves)) {
            try (Stream<Path> walk = Files.walk(saves)) {
                for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            } catch (IOException e) {
                throw new IllegalStateException("Could not clear the old airship world", e);
            }
        }
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
        minecraft.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void next(Stage following) {
        stage = following;
        ticks = 0;
    }

    private static void log(String message) {
        System.out.println("AIRSHIPSMOKE " + message);
    }
}
