package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.waypoint.TalkboxWaypoint;
import com.craisinlord.talkbox.core.api.waypoint.WaypointSink;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class AddonWaypoints {
    private AddonWaypoints() {}

    private record Shown(TbId id, Optional<String> objective, String label, Optional<TbId> dimension, double x, double y, double z,
            boolean followsNpc) implements TalkboxWaypoint {}

    public static void publish(List<QuestWaypointsMessage.Waypoint> waypoints) {
        Map<TbId, WaypointSink> sinks = AddonTypes.WAYPOINT_SINKS.entries();
        if (sinks.isEmpty()) {
            return;
        }
        List<TalkboxWaypoint> shown = waypoints.stream().map(AddonWaypoints::shown).toList();
        sinks.forEach((id, sink) -> {
            try {
                sink.update(shown);
            } catch (RuntimeException | LinkageError e) {
                AddonErrors.report(AddonErrors.WAYPOINT_SINK, id, e);
            }
        });
    }

    private static TalkboxWaypoint shown(QuestWaypointsMessage.Waypoint waypoint) {
        return new Shown(waypoint.quest(), waypoint.ofQuest() ? Optional.of(waypoint.objective()) : Optional.empty(), waypoint.label(),
                Optional.ofNullable(waypoint.dimension()), waypoint.x(), waypoint.y(), waypoint.z(), waypoint.npc());
    }
}
