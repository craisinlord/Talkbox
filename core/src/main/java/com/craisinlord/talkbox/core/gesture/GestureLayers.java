package com.craisinlord.talkbox.core.gesture;

import java.util.Objects;

public final class GestureLayers {
    private final GesturePose out;

    public GestureLayers(GesturePose out) {
        this.out = Objects.requireNonNull(out, "out");
    }

    public void add(Gesture gesture, long elapsedMillis, long totalMillis) {
        GesturePose next = new GesturePose();
        gesture.sample(elapsedMillis, totalMillis, next);
        out.layer(next);
    }
}
