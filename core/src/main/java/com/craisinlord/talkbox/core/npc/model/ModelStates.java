package com.craisinlord.talkbox.core.npc.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public final class ModelStates {
    public static final String IDLE = "idle";
    public static final String WALK = "walk";
    public static final String TALK = "talk";
    public static final String STAND = "stand";
    public static final String SIT = "sit";
    public static final String SLEEP = "sleep";
    public static final String LEAN = "lean";
    public static final String ARMS_CROSSED = "arms_crossed";
    public static final String KNEEL = "kneel";
    public static final String TALK_SUFFIX = "_talk";
    public static final List<String> POSES = List.of(SIT, SLEEP, LEAN, ARMS_CROSSED, KNEEL);
    public static final Set<String> KEYS = keys();

    private ModelStates() {}

    private static Set<String> keys() {
        Set<String> keys = new TreeSet<>(List.of(IDLE, WALK, TALK));
        for (String pose : POSES) {
            keys.add(pose);
            if (!pose.equals(SLEEP)) {
                keys.add(pose + TALK_SUFFIX);
            }
        }
        return Collections.unmodifiableSet(keys);
    }

    public static String pose(String raw) {
        String key = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (key.equals("crossed") || key.equals("cross_arms")) {
            return ARMS_CROSSED;
        }
        return POSES.contains(key) ? key : STAND;
    }

    public static List<String> wanted(String rawPose, boolean moving, boolean talking) {
        String pose = pose(rawPose);
        List<String> wanted = new ArrayList<>();
        if (pose.equals(SLEEP)) {
            wanted.add(SLEEP);
        } else {
            if (moving && !pose.equals(SIT)) {
                wanted.add(WALK);
            }
            if (!pose.equals(STAND)) {
                if (talking) {
                    wanted.add(pose + TALK_SUFFIX);
                }
                wanted.add(pose);
            }
            if (talking) {
                wanted.add(TALK);
            }
        }
        wanted.add(IDLE);
        return wanted;
    }
}
