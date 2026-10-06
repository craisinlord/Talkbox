package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.engine.QuestRecord;
import com.craisinlord.talkbox.core.quest.engine.WaypointPlanner;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.server.SequenceStage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

final class QuestWaypointBridge {
    static final int TIMER_RESYNC_TICKS = 200;
    static final String FEATURE = "questWaypoints";

    private final TalkboxServer server;
    private final Function<TbId, List<NpcHandle>> knownNpcs;

    QuestWaypointBridge(TalkboxServer server, Function<TbId, List<NpcHandle>> knownNpcs) {
        this.server = Objects.requireNonNull(server, "server");
        this.knownNpcs = Objects.requireNonNull(knownNpcs, "knownNpcs");
    }

    void update(OnlinePlayer player) {
        if (!server.isReady(player.id())) {
            return;
        }
        List<QuestWaypointsMessage.Waypoint> waypoints = server.config().features().isEnabled(FEATURE) ? compute(player) : List.of();
        if (!waypoints.equals(player.sentWaypoints())) {
            if (server.outbound().send(player.id(), new QuestWaypointsMessage(waypoints))) {
                player.sentWaypoints(waypoints);
            }
        }
    }

    boolean show(OnlinePlayer player, AddonWaypoint waypoint) {
        if (!player.addonWaypoints().containsKey(waypoint.id()) && player.addonWaypoints().size() >= QuestWaypointsMessage.MAX_WAYPOINTS) {
            return false;
        }
        player.addonWaypoints().put(waypoint.id(), waypoint);
        player.markWaypointsDirty();
        return true;
    }

    boolean hide(OnlinePlayer player, TbId id) {
        boolean hidden = player.addonWaypoints().remove(id) != null;
        if (hidden) {
            player.markWaypointsDirty();
        }
        return hidden;
    }

    void forget(OnlinePlayer player) {
        player.sentWaypoints(null);
    }

    void resyncTimers(OnlinePlayer player) {
        if (!server.isReady(player.id())) {
            return;
        }
        for (Map.Entry<TbId, QuestRecord> entry : player.progress().records().entrySet()) {
            if (entry.getValue().state() != QuestState.ACTIVE) {
                continue;
            }
            Optional<QuestDefinition> def = server.content().quests().quest(entry.getKey());
            if (def.isPresent() && def.get().hasTimers()) {
                server.outbound().send(player.id(), QuestMessages.forQuest(player.quests(), entry.getKey()));
            }
        }
    }

    List<QuestWaypointsMessage.Waypoint> compute(OnlinePlayer player) {
        List<QuestWaypointsMessage.Waypoint> result = new ArrayList<>();
        for (WaypointPlanner.Planned planned : WaypointPlanner.plan(server.content().quests(), player.progress(),
                npc -> locate(player.id(), npc))) {
            String label = planned.label().isEmpty() ? planned.objective()
                    : QuestDelta.Objective.format(Texts.plain(planned.label()), planned.progress(), planned.required());
            String key = Texts.translateKey(planned.label());
            result.add(new QuestWaypointsMessage.Waypoint(planned.quest(),
                    Texts.clip(planned.objective(), QuestWaypointsMessage.MAX_KEY_CHARS),
                    Texts.clip(label, QuestWaypointsMessage.MAX_LABEL_CHARS),
                    planned.dimension(),
                    snap(planned.pos().x()), snap(planned.pos().y()), snap(planned.pos().z()),
                    planned.npc(), planned.handle(),
                    key == null ? null : new QuestWaypointsMessage.Label(key, planned.progress(), planned.required())));
        }
        for (AddonWaypoint waypoint : player.addonWaypoints().values()) {
            if (result.size() >= QuestWaypointsMessage.MAX_WAYPOINTS) {
                break;
            }
            WaypointPlanner.resolve(waypoint.spec(), npc -> locate(player.id(), npc)).ifPresent(at -> result.add(
                    QuestWaypointsMessage.Waypoint.addon(waypoint.id(), Texts.clip(waypoint.label(), QuestWaypointsMessage.MAX_LABEL_CHARS),
                            at.dimension(), snap(at.pos().x()), snap(at.pos().y()), snap(at.pos().z()), waypoint.spec().followsNpc(),
                            at.handle())));
        }
        return result;
    }

    private Optional<WaypointPlanner.Located> locate(UUID player, TbId npc) {
        SequenceStage stage = server.platform().sequenceStage();
        Optional<TbId> playerDimension = server.behaviors().stage().playerDimension(player);
        Vec3 playerPos = stage.playerPosition(player);
        WaypointPlanner.Located best = null;
        double bestScore = Double.MAX_VALUE;
        for (NpcHandle handle : knownNpcs.apply(npc)) {
            if (handle.kind() == NpcHandle.Kind.VIRTUAL) {
                continue;
            }
            Optional<Vec3> pos = stage.npcPosition(handle);
            if (pos.isEmpty() || !server.isNpcVisible(player, handle)) {
                continue;
            }
            TbId dimension = server.behaviors().stage().npcDimension(handle).orElse(null);
            boolean sameDimension = dimension == null || playerDimension.map(dimension::equals).orElse(true);
            double score = (playerPos == null ? 0 : pos.get().distanceTo(playerPos)) + (sameDimension ? 0 : 1.0e9);
            if (best == null || score < bestScore) {
                best = new WaypointPlanner.Located(dimension, pos.get(), handle);
                bestScore = score;
            }
        }
        return Optional.ofNullable(best).map(found -> new WaypointPlanner.Located(found.dimension(), found.pos(),
                server.platform().resolveNpc(found.handle().handle()).orElse(found.handle())));
    }

    private static double snap(double value) {
        return Math.floor(value) + 0.5;
    }
}
