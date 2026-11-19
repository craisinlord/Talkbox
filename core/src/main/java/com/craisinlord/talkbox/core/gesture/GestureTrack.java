package com.craisinlord.talkbox.core.gesture;

import java.util.List;

final class GestureTrack {
    record Key(float time, float[] arriving, float[] leaving, GestureEase ease) {
        Key(float time, float[] value, GestureEase ease) {
            this(time, value, value, ease);
        }
    }

    private final GestureChannel channel;
    private final Key[] keys;

    GestureTrack(GestureChannel channel, List<Key> sortedKeys) {
        if (sortedKeys.isEmpty()) {
            throw new IllegalArgumentException("A track needs a keyframe");
        }
        this.channel = channel;
        this.keys = new Key[sortedKeys.size()];
        for (int i = 0; i < keys.length; i++) {
            Key key = sortedKeys.get(i);
            float[] arriving = converted(key.arriving());
            float[] leaving = key.leaving() == key.arriving() ? arriving : converted(key.leaving());
            keys[i] = new Key(key.time(), arriving, leaving, key.ease());
        }
    }

    private float[] converted(float[] authored) {
        float[] result = new float[channel.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = authored[i] * channel.unit(i);
        }
        return result;
    }

    int keyCount() {
        return keys.length;
    }

    float end() {
        return keys[keys.length - 1].time();
    }

    void apply(float seconds, float[] scratch, GesturePose out) {
        sample(seconds, scratch);
        channel.apply(scratch, out);
    }

    private void sample(float seconds, float[] value) {
        int next = firstAfter(seconds);
        if (next == 0) {
            copy(keys[0].arriving(), value);
            return;
        }
        Key from = keys[next - 1];
        if (next == keys.length) {
            copy(from.leaving(), value);
            return;
        }
        Key to = keys[next];
        float linear = (seconds - from.time()) / (to.time() - from.time());
        if (to.ease() == GestureEase.SMOOTH) {
            float[] before = next >= 2 ? keys[next - 2].leaving() : from.leaving();
            float[] after = next + 1 < keys.length ? keys[next + 1].arriving() : to.arriving();
            for (int i = 0; i < channel.size(); i++) {
                value[i] = curve(before[i], from.leaving()[i], to.arriving()[i], after[i], linear);
            }
            return;
        }
        float progress = to.ease().progress(linear);
        for (int i = 0; i < channel.size(); i++) {
            value[i] = from.leaving()[i] + (to.arriving()[i] - from.leaving()[i]) * progress;
        }
    }

    private int firstAfter(float seconds) {
        int low = 0;
        int high = keys.length;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (keys[middle].time() <= seconds) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private void copy(float[] from, float[] to) {
        System.arraycopy(from, 0, to, 0, channel.size());
    }

    static float curve(float before, float from, float to, float after, float t) {
        float startSlope = (to - before) * 0.5f;
        float endSlope = (after - from) * 0.5f;
        float t2 = t * t;
        float t3 = t2 * t;
        return (2f * from - 2f * to + startSlope + endSlope) * t3 + (-3f * from + 3f * to - 2f * startSlope - endSlope) * t2
                + startSlope * t + from;
    }
}
