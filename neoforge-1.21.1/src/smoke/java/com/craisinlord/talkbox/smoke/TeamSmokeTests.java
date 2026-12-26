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
import com.craisinlord.talkbox.core.team.Teams;
import com.mojang.authlib.GameProfile;
import dev.tysontheember.embersteamsandclaims.team.Rank;
import dev.tysontheember.embersteamsandclaims.team.Team;
import dev.tysontheember.embersteamsandclaims.team.TeamStore;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("talkbox")
@PrefixGameTestTemplate(false)
public final class TeamSmokeTests {
    private static final TbId NPC = TbId.of("smoke", "friend");

    private static final String TRIGGERS = """
            { "format": 1, "triggers": [ { "id": "third_village",
              "event": { "type": "flag", "variable": "team.third_village", "to": true },
              "actions": [ { "type": "talkbox:set_flag", "flag": "player.heard" } ] } ] }
            """;

    private TeamSmokeTests() {}

    @GameTest(template = "smoke", timeoutTicks = 400, batch = "teams")
    public static void partiesShareProgress(GameTestHelper helper) {
        ReloadReport report = RunningServer.get().orElseThrow().onContentReload(Map.of("trigger", Map.of(TbId.of("smoke", "teams"), TRIGGERS)));
        helper.assertTrue(report.success() && report.problems().isEmpty(), "The team trigger did not load: " + report.problems());
        ServerPlayer first = join(helper, "team-first");
        ServerPlayer second = join(helper, "team-second");
        ServerPlayer stranger = join(helper, "team-stranger");
        UUID a = first.getUUID();
        UUID b = second.getUUID();
        UUID c = stranger.getUUID();
        TeamStore store = TeamStore.get(helper.getLevel().getServer());
        Team[] party = new Team[1];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    for (UUID id : new UUID[] {a, b, c}) {
                        helper.assertTrue(joined(id), "Talkbox has not loaded the players yet");
                    }
                })
                .thenExecute(() -> {
                    TalkboxServerApi.setFlag(a, "team.first_village", true);
                    TalkboxServerApi.setFlag(b, "team.second_village", true);
                    TalkboxServerApi.setVariable(a, "team.favours", Value.of(2));
                    TalkboxServerApi.setVariable(b, "team.favours", Value.of(5));
                    TalkboxServerApi.addAffinity(a, NPC, 30);
                    TalkboxServerApi.addAffinity(b, NPC, 10);
                    helper.assertFalse(TalkboxServerApi.flag(b, "team.first_village"), "Players without a party share progress");
                    store.teamOf(a, "Smoke", 0xFFFFFF, 0L);
                    helper.assertTrue(Teams.GLOBAL.teamOf(a).isEmpty(), "A personal team counts as a party");
                })
                .thenExecute(() -> {
                    party[0] = createParty(helper, store, a);
                    store.join(party[0], b, Rank.MEMBER);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(Teams.GLOBAL.teamOf(a).isPresent() && Teams.GLOBAL.teamOf(a).equals(Teams.GLOBAL.teamOf(b)), "The party was not found");
                    for (UUID id : new UUID[] {a, b}) {
                        helper.assertTrue(TalkboxServerApi.flag(id, "team.first_village"), "The first member's progress was lost on joining");
                        helper.assertTrue(TalkboxServerApi.flag(id, "team.second_village"), "The second member's progress was lost on joining");
                        helper.assertTrue(number(id, "team.favours") == 5, "Counts did not keep the higher number");
                        helper.assertTrue(TalkboxServerApi.affinity(id, NPC).orElse(0.0) == 30, "Affinity did not keep the higher value");
                    }
                    TalkboxServerApi.setFlag(b, "team.third_village", true);
                    TalkboxServerApi.setFlag(b, "player.private", true);
                    TalkboxServerApi.addAffinity(b, NPC, 5);
                    helper.assertTrue(TalkboxServerApi.flag(a, "team.third_village"), "A teammate does not see new progress");
                    helper.assertTrue(TalkboxServerApi.affinity(a, NPC).orElse(0.0) == 35, "A teammate does not see new affinity");
                    helper.assertFalse(TalkboxServerApi.flag(a, "player.private"), "Personal progress was shared");
                    helper.assertFalse(TalkboxServerApi.flag(c, "team.third_village"), "A player outside the party sees its progress");
                    helper.assertTrue(TalkboxServerApi.affinity(c, NPC).orElse(0.0) == 0, "A player outside the party shares its affinity");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(TalkboxServerApi.flag(a, "player.heard"), "A teammate's trigger did not fire");
                    helper.assertTrue(TalkboxServerApi.flag(b, "player.heard"), "The player's own trigger did not fire");
                    helper.assertFalse(TalkboxServerApi.flag(c, "player.heard"), "A trigger fired outside the party");
                    store.leave(party[0], b);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(Teams.GLOBAL.teamOf(b).isEmpty(), "The player is still in the party");
                    helper.assertTrue(TalkboxServerApi.flag(b, "team.first_village") && TalkboxServerApi.flag(b, "team.third_village"),
                            "Leaving the party lost its progress");
                    helper.assertTrue(TalkboxServerApi.affinity(b, NPC).orElse(0.0) == 35, "Leaving the party lost its affinity");
                    TalkboxServerApi.setFlag(b, "team.after", true);
                    TalkboxServerApi.addAffinity(b, NPC, 10);
                    helper.assertFalse(TalkboxServerApi.flag(a, "team.after"), "Progress after leaving still reaches the party");
                    helper.assertTrue(TalkboxServerApi.affinity(a, NPC).orElse(0.0) == 35, "Affinity after leaving still reaches the party");
                    for (ServerPlayer player : new ServerPlayer[] {first, second, stranger}) {
                        leave(player);
                    }
                })
                .thenSucceed();
    }

    private static Team createParty(GameTestHelper helper, TeamStore store, UUID owner) {
        dev.tysontheember.embersteamsandclaims.team.Teams.create(store, dev.tysontheember.embersteamsandclaims.claim.ClaimStore.get(helper.getLevel().getServer()),
                dev.tysontheember.embersteamsandclaims.config.Configs.rules(), owner, "Smoke" + owner.toString().substring(0, 6), 0L);
        Team party = store.party(owner);
        helper.assertTrue(party != null, "The party could not be created");
        return party;
    }

    private static double number(UUID player, String variable) {
        return TalkboxServerApi.variable(player, variable).map(Value::asNumber).orElse(0.0);
    }

    private static ServerPlayer join(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        Talkbox.runtime().platform().orElseThrow().beginJoin(player);
        RunningServer.get().orElseThrow().onPlayerJoin(player.getUUID());
        return player;
    }

    private static boolean joined(UUID player) {
        TalkboxServer server = RunningServer.get().orElseThrow();
        if (!server.isReady(player)) {
            server.onPayload(player, FrameCodec.standard().encodeServerbound(ClientReady.current()));
        }
        return server.isReady(player) && TalkboxServerApi.setFlag(player, "player.loaded", true);
    }

    private static void leave(ServerPlayer player) {
        RunningServer.get().orElseThrow().onPlayerLeave(player.getUUID());
        Talkbox.runtime().platform().orElseThrow().endJoin(player);
    }
}
