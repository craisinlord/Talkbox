package com.craisinlord.talkbox.client.entity;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public enum NpcPose {
    STAND,
    SIT,
    LEAN,
    CROSSED,
    KNEEL,
    SLEEP;

    private static final int MAX_PARSED = 256;
    private static final Map<String, NpcPose> PARSED = new ConcurrentHashMap<>();

    public static NpcPose parse(String value) {
        if (value == null || value.isEmpty()) {
            return STAND;
        }
        NpcPose known = PARSED.get(value);
        if (known == null) {
            known = read(value);
            if (PARSED.size() < MAX_PARSED) {
                PARSED.put(value, known);
            }
        }
        return known;
    }

    private static NpcPose read(String value) {
        String key = value.trim().toUpperCase(Locale.ROOT);
        if (key.equals("ARMS_CROSSED") || key.equals("CROSS_ARMS")) {
            return CROSSED;
        }
        for (NpcPose pose : values()) {
            if (pose.name().equals(key)) {
                return pose;
            }
        }
        return STAND;
    }
}
