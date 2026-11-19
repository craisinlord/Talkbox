package com.craisinlord.talkbox.core.gesture;

import java.util.List;

final class KeyframeMotion implements Gesture.Motion {
    private static final int WIDEST = 3;

    private final List<GestureTrack> tracks;
    private final float length;
    private final boolean loop;

    KeyframeMotion(List<GestureTrack> tracks, float length, boolean loop) {
        this.tracks = List.copyOf(tracks);
        this.length = length;
        this.loop = loop && length > 0f;
    }

    @Override
    public void at(float seconds, GesturePose out) {
        float time = loop ? seconds % length : seconds;
        float[] scratch = new float[WIDEST];
        for (GestureTrack track : tracks) {
            track.apply(time, scratch, out);
        }
    }
}
