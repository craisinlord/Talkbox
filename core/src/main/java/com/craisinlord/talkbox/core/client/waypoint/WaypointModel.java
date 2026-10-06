package com.craisinlord.talkbox.core.client.waypoint;

import com.craisinlord.talkbox.core.addon.AddonWaypoints;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class WaypointModel {
    private final WaypointSinks sinks;
    private List<QuestWaypointsMessage.Waypoint> waypoints = List.of();
    private int revision;
    private List<QuestWaypointsMessage.Waypoint> filtered;
    private List<QuestWaypointsMessage.Waypoint> filteredFrom;
    private TbId filteredDimension;

    public WaypointModel() {
        this(WaypointSinks.GLOBAL);
    }

    public WaypointModel(WaypointSinks sinks) {
        this.sinks = sinks;
    }

    public void apply(QuestWaypointsMessage message) {
        waypoints = message.waypoints();
        revision++;
        publish(waypoints);
    }

    public void clear() {
        if (!waypoints.isEmpty()) {
            waypoints = List.of();
            revision++;
        }
        publish(List.of());
    }

    private void publish(List<QuestWaypointsMessage.Waypoint> current) {
        sinks.publish(current);
        AddonWaypoints.publish(current);
    }

    public List<QuestWaypointsMessage.Waypoint> all() {
        return waypoints;
    }

    public int revision() {
        return revision;
    }

    public Optional<QuestWaypointsMessage.Waypoint> find(TbId quest, String objective) {
        for (QuestWaypointsMessage.Waypoint waypoint : waypoints) {
            if (waypoint.quest().equals(quest) && waypoint.objective().equals(objective)) {
                return Optional.of(waypoint);
            }
        }
        return Optional.empty();
    }

    public List<QuestWaypointsMessage.Waypoint> inDimension(TbId dimension) {
        if (filtered == null || filteredFrom != waypoints || !Objects.equals(filteredDimension, dimension)) {
            List<QuestWaypointsMessage.Waypoint> found = new ArrayList<>(waypoints.size());
            for (QuestWaypointsMessage.Waypoint waypoint : waypoints) {
                if (waypoint.dimension() == null || waypoint.dimension().equals(dimension)) {
                    found.add(waypoint);
                }
            }
            filtered = Collections.unmodifiableList(found);
            filteredFrom = waypoints;
            filteredDimension = dimension;
        }
        return filtered;
    }
}
