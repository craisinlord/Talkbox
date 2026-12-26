package com.craisinlord.talkbox.smoke;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.net.frame.FrameCodec;
import com.craisinlord.talkbox.core.net.message.ClientReady;
import com.craisinlord.talkbox.core.server.ReloadReport;
import com.craisinlord.talkbox.core.server.TalkboxServer;
import com.craisinlord.talkbox.mc.combat.CombatTags;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class CutsceneSmokeTests {
    private static final TbId ENDING = TbId.of("smoke", "ending");
    private static final TbId WAITING = TbId.of("smoke", "waiting");
    private static final TbId GO = TbId.of("smoke", "go");

    private static final String TRIGGERS = """
            { "format": 1, "triggers": [
              { "id": "ending", "event": { "type": "flag", "variable": "player.play_ending", "to": true }, "once": true,
                "start": "@sequence:smoke:ending" },
              { "id": "waiting", "event": { "type": "flag", "variable": "player.play_waiting", "to": true }, "once": true,
                "start": "@sequence:smoke:waiting", "actions": [ { "type": "talkbox:add", "variable": "player.launches", "amount": 1 } ] } ] }
            """;

    private static final String CALM_TRIGGER = """
            { "format": 1, "triggers": [
              { "id": "arrive", "event": { "type": "flag", "variable": "player.arrive", "to": true }, "once": true, "when_calm": true,
                "start": "@sequence:smoke:ending" } ] }
            """;

    private static final String INSIDE_TRIGGER = """
            { "format": 1, "triggers": [
              { "id": "arrive", "event": { "type": "flag", "variable": "player.arrive", "to": true }, "once": true, "when_calm": true,
                "inside": "desert_pyramid", "start": "@sequence:smoke:ending" } ] }
            """;

    private static final String ENDING_SEQUENCE = """
            { "format": 1, "skippable": false, "tracks": { "main": [
              { "type": "wait", "seconds": 60 },
              { "type": "run_actions", "actions": [ { "type": "talkbox:add", "variable": "player.endings", "amount": 1 } ] } ] } }
            """;

    private static final String WAITING_SEQUENCE = """
            { "format": 1, "tracks": { "main": [
              { "type": "run_actions", "actions": [ { "type": "talkbox:add", "variable": "player.rewards", "amount": 1 } ] },
              { "type": "wait", "until": "smoke:go" },
              { "type": "run_actions", "actions": [ { "type": "talkbox:set_flag", "flag": "player.waited" } ] } ] } }
            """;

    private CutsceneSmokeTests() {}

    @GameTest(template = "smoke", timeoutTicks = 600, batch = "cutscenes")
    public static void leavingKeepsStoryProgress(GameTestHelper helper) {
        ReloadReport report = server().onContentReload(Map.of(
                "trigger", Map.of(TbId.of("smoke", "cutscenes"), TRIGGERS),
                "sequence", Map.of(ENDING, ENDING_SEQUENCE, WAITING, WAITING_SEQUENCE)));
        helper.assertTrue(report.success() && report.problems().isEmpty(), "The cutscenes did not load: " + report.problems());
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "cutscene"));
        UUID id = player.getUUID();
        join(player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player yet"))
                .thenExecute(() -> TalkboxServerApi.setFlag(id, "player.play_ending", true))
                .thenWaitUntil(() -> playing(helper, id, ENDING))
                .thenExecute(() -> {
                    leave(player);
                    join(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player again"))
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(number(id, "player.endings") == 1, "Leaving ran the rest of the cutscene " + number(id, "player.endings") + " times");
                    helper.assertTrue(server().currentSequence(id).isEmpty(), "A finished cutscene played again");
                    TalkboxServerApi.setFlag(id, "player.play_waiting", true);
                })
                .thenWaitUntil(() -> playing(helper, id, WAITING))
                .thenIdle(5)
                .thenExecute(() -> {
                    leave(player);
                    join(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player again"))
                .thenExecute(() -> helper.assertFalse(TalkboxServerApi.flag(id, "player.waited"), "Leaving passed a wait for an event"))
                .thenWaitUntil(() -> playing(helper, id, WAITING))
                .thenIdle(5)
                .thenExecute(() -> server().postSequenceEvent(id, GO))
                .thenWaitUntil(() -> helper.assertTrue(TalkboxServerApi.flag(id, "player.waited"), "The repeated cutscene did not finish"))
                .thenExecute(() -> {
                    helper.assertTrue(number(id, "player.rewards") == 1, "The repeated cutscene gave its reward " + number(id, "player.rewards") + " times");
                    helper.assertTrue(number(id, "player.launches") == 1, "The trigger ran its actions " + number(id, "player.launches") + " times");
                    leave(player);
                })
                .thenSucceed();
    }

    @GameTest(template = "smoke", timeoutTicks = 1800, batch = "cutscene_missed_event")
    public static void repeatedScenesGiveUpOnMissedEvents(GameTestHelper helper) {
        ReloadReport report = server().onContentReload(Map.of(
                "trigger", Map.of(TbId.of("smoke", "missed"), TRIGGERS),
                "sequence", Map.of(ENDING, ENDING_SEQUENCE, WAITING, WAITING_SEQUENCE)));
        helper.assertTrue(report.success() && report.problems().isEmpty(), "The cutscenes did not load: " + report.problems());
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "missing"));
        UUID id = player.getUUID();
        join(player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player yet"))
                .thenExecute(() -> TalkboxServerApi.setFlag(id, "player.play_waiting", true))
                .thenWaitUntil(() -> playing(helper, id, WAITING))
                .thenIdle(5)
                .thenExecute(() -> {
                    leave(player);
                    join(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player again"))
                .thenWaitUntil(() -> playing(helper, id, WAITING))
                .thenIdle(400)
                .thenExecute(() -> helper.assertFalse(TalkboxServerApi.flag(id, "player.waited"), "The wait was given up too early"))
                .thenWaitUntil(() -> helper.assertTrue(TalkboxServerApi.flag(id, "player.waited"), "The repeated cutscene still waits for a missed event"))
                .thenExecute(() -> leave(player))
                .thenSucceed();
    }

    @GameTest(template = "smoke", timeoutTicks = 800, batch = "cutscene_protection")
    public static void cutscenesProtectThePlayer(GameTestHelper helper) {
        ReloadReport report = server().onContentReload(Map.of(
                "trigger", Map.of(TbId.of("smoke", "protection"), CALM_TRIGGER),
                "sequence", Map.of(ENDING, ENDING_SEQUENCE)));
        helper.assertTrue(report.success() && report.problems().isEmpty(), "The cutscene did not load: " + report.problems());
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        ServerPlayer player = new HurtablePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "protected"));
        UUID id = player.getUUID();
        player.setPos(helper.absoluteVec(new Vec3(5.5, 2, 5.5)));
        join(player);
        Mob husk = helper.spawn(EntityType.HUSK, new Vec3(5.5, 2, 9.5));
        husk.setNoAi(true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player yet"))
                .thenExecute(() -> {
                    helper.assertTrue(hit(player), "The player could not be hurt before the cutscene");
                    helper.assertTrue(husk.canAttack(player), "The husk could not attack the player before the cutscene");
                    husk.setTarget(player);
                    husk.addTag(CombatTags.ENEMY);
                    server().playSequence(id, ENDING);
                    playing(helper, id, ENDING);
                    helper.assertTrue(husk.getTarget() == null, "The husk kept its target");
                    helper.assertFalse(husk.canAttack(player), "The husk can still pick the player");
                    helper.assertFalse(hit(player), "The player was hurt during the cutscene");
                    server().finishSequence(id);
                    helper.assertFalse(hit(player), "The player was hurt right after the cutscene");
                })
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertTrue(husk.getTarget() == player, "The battle enemy did not go back to the player");
                    helper.assertTrue(husk.canAttack(player), "The husk still ignores the player");
                    helper.assertTrue(hit(player), "The player is still protected");
                    TalkboxServerApi.setFlag(id, "player.arrive", true);
                })
                .thenIdle(60)
                .thenExecute(() -> helper.assertTrue(server().currentSequence(id).isEmpty(), "The arrival scene started during a fight"))
                .thenWaitUntil(() -> playing(helper, id, ENDING))
                .thenExecute(() -> {
                    server().finishSequence(id);
                    leave(player);
                })
                .thenSucceed();
    }

    @GameTest(template = "smoke", timeoutTicks = 600, batch = "cutscene_place")
    public static void arrivalScenesWaitForTheirPlace(GameTestHelper helper) {
        ReloadReport report = server().onContentReload(Map.of(
                "trigger", Map.of(TbId.of("smoke", "place"), INSIDE_TRIGGER),
                "sequence", Map.of(ENDING, ENDING_SEQUENCE)));
        helper.assertTrue(report.success() && report.problems().isEmpty(), "The cutscene did not load: " + report.problems());
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "arriving"));
        UUID id = player.getUUID();
        player.setPos(helper.absoluteVec(new Vec3(5.5, 2, 5.5)));
        join(player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player yet"))
                .thenExecute(() -> TalkboxServerApi.setFlag(id, "player.arrive", true))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(server().currentSequence(id).isEmpty(), "The scene started outside its structure");
                    leave(player);
                    join(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player again"))
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertTrue(server().currentSequence(id).isEmpty(), "The scene started outside its structure after joining again");
                    placePyramid(helper);
                })
                .thenWaitUntil(() -> playing(helper, id, ENDING))
                .thenExecute(() -> {
                    server().finishSequence(id);
                    leave(player);
                    join(player);
                })
                .thenWaitUntil(() -> helper.assertTrue(joined(id), "Talkbox has not loaded the player a third time"))
                .thenIdle(100)
                .thenExecute(() -> {
                    helper.assertTrue(server().currentSequence(id).isEmpty(), "The scene played twice");
                    leave(player);
                })
                .thenSucceed();
    }

    private static void placePyramid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 5));
        ChunkPos chunk = new ChunkPos(pos);
        Structure pyramid = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.DESERT_PYRAMID);
        DesertPyramidPiece piece = new DesertPyramidPiece(level.random, chunk.getMinBlockX(), chunk.getMinBlockZ());
        piece.move(0, pos.getY() - piece.getBoundingBox().minY() - 1, 0);
        StructureStart start = new StructureStart(pyramid, chunk, 0, new PiecesContainer(List.of(piece)));
        level.getChunk(chunk.x, chunk.z).setStartForStructure(pyramid, start);
        level.getChunk(chunk.x, chunk.z).addReferenceForStructure(pyramid, chunk.toLong());
    }

    private static final class HurtablePlayer extends FakePlayer {
        private HurtablePlayer(ServerLevel level, GameProfile profile) {
            super(level, profile);
            try {
                Field protection = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                protection.setAccessible(true);
                protection.setInt(this, 0);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public boolean isInvulnerableTo(DamageSource source) {
            return false;
        }
    }

    private static boolean hit(ServerPlayer player) {
        player.invulnerableTime = 0;
        player.setHealth(player.getMaxHealth());
        return player.hurt(player.damageSources().generic(), 2) && player.getHealth() < player.getMaxHealth();
    }

    private static TalkboxServer server() {
        return RunningServer.get().orElseThrow();
    }

    private static void playing(GameTestHelper helper, UUID player, TbId sequence) {
        helper.assertTrue(server().currentSequence(player).equals(Optional.of(sequence)), sequence + " is not playing");
    }

    private static double number(UUID player, String variable) {
        return TalkboxServerApi.variable(player, variable).map(Value::asNumber).orElse(0.0);
    }

    private static void join(ServerPlayer player) {
        Talkbox.runtime().platform().orElseThrow().beginJoin(player);
        server().onPlayerJoin(player.getUUID());
    }

    private static boolean joined(UUID player) {
        if (!server().isReady(player)) {
            server().onPayload(player, FrameCodec.standard().encodeServerbound(ClientReady.current()));
        }
        return server().isReady(player) && TalkboxServerApi.setFlag(player, "player.loaded", true);
    }

    private static void leave(ServerPlayer player) {
        server().onPlayerLeave(player.getUUID());
        Talkbox.runtime().platform().orElseThrow().endJoin(player);
    }
}
