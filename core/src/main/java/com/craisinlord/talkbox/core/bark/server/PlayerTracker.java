package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.bark.BarkKeys;
import com.craisinlord.talkbox.core.logic.builtin.TimeCondition;
import com.craisinlord.talkbox.core.logic.builtin.WeatherCondition;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class PlayerTracker {
    static final long NEVER = Long.MIN_VALUE;

    record Near(String key, NpcHandle handle, double distance) {}

    private final Map<String, Near> near = new HashMap<>();
    private List<Near> byDistance = List.of();
    final Map<String, Long> idleDue = new HashMap<>();
    TimeCondition.Period phase;
    WeatherCondition.Weather weather;
    HeldItem held;
    long lastBark = NEVER;

    List<Near> replace(Map<NpcHandle, Double> distances) {
        List<Near> before = byDistance;
        near.clear();
        if (distances != null) {
            distances.forEach((handle, distance) -> {
                if (handle != null && distance != null && !Double.isNaN(distance)) {
                    String key = BarkKeys.key(handle);
                    near.put(key, new Near(key, handle, distance));
                }
            });
        }
        List<Near> sorted = new ArrayList<>(near.values());
        sorted.sort(Comparator.comparingDouble(Near::distance).thenComparing(Near::key));
        byDistance = sorted;
        return before;
    }

    Near near(String key) {
        return near.get(key);
    }

    double distance(NpcHandle handle) {
        Near found = near.get(BarkKeys.key(handle));
        return found == null ? Double.NaN : found.distance();
    }

    List<Near> byDistance() {
        return byDistance;
    }
}
