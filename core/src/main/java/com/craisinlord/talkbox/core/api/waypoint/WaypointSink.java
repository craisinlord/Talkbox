package com.craisinlord.talkbox.core.api.waypoint;

import java.util.List;

@FunctionalInterface
public interface WaypointSink {
    void update(List<TalkboxWaypoint> waypoints);
}
