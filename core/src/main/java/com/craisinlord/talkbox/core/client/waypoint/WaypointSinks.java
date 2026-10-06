package com.craisinlord.talkbox.core.client.waypoint;

import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

public final class WaypointSinks {
    public static final WaypointSinks GLOBAL = new WaypointSinks();

    private final List<WaypointSink> sinks = new CopyOnWriteArrayList<>();
    private volatile List<QuestWaypointsMessage.Waypoint> last = List.of();
    private volatile TbLog log;

    public void register(WaypointSink sink) {
        sinks.add(Objects.requireNonNull(sink, "sink"));
        deliver(sink, last);
    }

    public void unregister(WaypointSink sink) {
        sinks.remove(sink);
    }

    public int size() {
        return sinks.size();
    }

    public void setLog(TbLog value) {
        log = value;
    }

    public void publish(List<QuestWaypointsMessage.Waypoint> waypoints) {
        last = List.copyOf(waypoints);
        for (WaypointSink sink : sinks) {
            deliver(sink, last);
        }
    }

    private void deliver(WaypointSink sink, List<QuestWaypointsMessage.Waypoint> waypoints) {
        try {
            sink.update(waypoints);
        } catch (RuntimeException | LinkageError e) {
            TbLog current = log;
            if (current != null) {
                current.warn("Talkbox waypoint integration " + sink.getClass().getSimpleName() + " failed: " + e);
            }
        }
    }
}
