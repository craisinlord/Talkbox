package com.craisinlord.talkbox.core.client.marker;

import java.util.Map;

public final class HeadLayout {
    public static final float LINE_HEIGHT = 9f;
    public static final float LABEL_SCALE = 0.025f;
    public static final float LABEL_OFFSET = 0.5f;
    public static final float MARKER_SCALE = 2.5f;
    public static final float MARKER_GAP = 4f;
    public static final float MARKER_BOB_PIXELS = 2.5f;
    public static final float OVERLAY_SCALE = 0.02f;
    public static final double LABEL_STACK = 0.45;
    public static final double MARKER_SPACE = 0.65;
    public static final double EMOTE_GAP = 0.1;
    public static final double NEAR_DISTANCE = 8.0;
    public static final double DISTANCE_FALLOFF = 24.0;
    public static final float MAX_DISTANCE_BOOST = 2f;
    public static final double WAYPOINT_GAP = 0.15;
    public static final double WAYPOINT_MAX_RENDER = 40.0;
    public static final float WAYPOINT_SCALE = 1.4f;
    public static final int WAYPOINT_LINES = 2;
    public static final float WAYPOINT_SPACING = 3f;

    private static final Map<String, Float> HEADROOM = Map.of("minecraft:witch", 0.4f);

    public record Head(boolean plate, boolean name, boolean title, boolean marker, double barkPixels, double emotePixels, double distance) {}

    private HeadLayout() {}

    public static float headroom(String entityType) {
        return HEADROOM.getOrDefault(entityType, 0f);
    }

    public static float boost(double distance) {
        return (float) Math.min(MAX_DISTANCE_BOOST, 1.0 + Math.max(0.0, distance - NEAR_DISTANCE) / DISTANCE_FALLOFF);
    }

    public static double plateTop(Head head) {
        if (!head.plate()) {
            return head.marker() ? (LINE_HEIGHT * MARKER_SCALE + MARKER_BOB_PIXELS) * OVERLAY_SCALE * boost(head.distance()) : 0.0;
        }
        float title = head.title() ? LINE_HEIGHT + 1 : 0f;
        if (head.marker()) {
            float name = head.name() ? LINE_HEIGHT : 0f;
            return (title + name + MARKER_GAP + LINE_HEIGHT * MARKER_SCALE + MARKER_BOB_PIXELS) * LABEL_SCALE;
        }
        return head.name() ? title * LABEL_SCALE : 0.0;
    }

    public static double overlayBase(Head head) {
        double marker = head.marker() ? plateTop(head) + EMOTE_GAP : 0.0;
        if (!head.plate()) {
            return head.marker() ? Math.max(MARKER_SPACE, marker) : 0.0;
        }
        return Math.max(LABEL_STACK, marker);
    }

    public static double waypointLift(Head head) {
        double overlay = OVERLAY_SCALE * boost(head.distance());
        double top = plateTop(head);
        double above = overlayBase(head);
        if (head.barkPixels() > 0) {
            above += head.barkPixels() * overlay;
            top = Math.max(top, above);
            above += EMOTE_GAP;
        }
        if (head.emotePixels() > 0) {
            top = Math.max(top, above + head.emotePixels() * overlay);
        }
        return top + WAYPOINT_GAP;
    }

    public static double waypointRise(Head head, int below) {
        double drawn = Math.min(head.distance(), WAYPOINT_MAX_RENDER);
        double lift = head.distance() > 0 ? waypointLift(head) * drawn / head.distance() : waypointLift(head);
        return lift / (OVERLAY_SCALE * WAYPOINT_SCALE * boost(drawn)) + below * (LINE_HEIGHT * WAYPOINT_LINES + WAYPOINT_SPACING);
    }
}
