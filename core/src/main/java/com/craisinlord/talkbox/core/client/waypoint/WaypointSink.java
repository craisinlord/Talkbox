package com.craisinlord.talkbox.core.client.waypoint;

import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import java.util.List;

public interface WaypointSink {
    void update(List<QuestWaypointsMessage.Waypoint> waypoints);

    default void clear() {
        update(List.of());
    }
}
