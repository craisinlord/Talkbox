package com.craisinlord.talkbox.core.present.effect;

import java.util.Arrays;

public final class Gradient {
    private final int[] stops;

    private Gradient(int[] stops) {
        this.stops = stops;
    }

    public static Gradient of(int... stops) {
        if (stops == null || stops.length == 0) {
            throw new IllegalArgumentException("A gradient needs at least one color stop");
        }
        return new Gradient(stops.clone());
    }

    public int stop(int index) {
        return stops[index];
    }

    public int colorAt(float t) {
        if (stops.length == 1 || t <= 0f || Float.isNaN(t)) {
            return stops[0];
        }
        if (t >= 1f) {
            return stops[stops.length - 1];
        }
        float position = t * (stops.length - 1);
        int segment = (int) position;
        return ColorMath.lerp(stops[segment], stops[segment + 1], position - segment);
    }

    public int colorAcross(int index, int count) {
        return colorAt(count <= 1 ? 0f : index / (float) (count - 1));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Gradient gradient && Arrays.equals(stops, gradient.stops);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(stops);
    }

    @Override
    public String toString() {
        return "Gradient" + Arrays.toString(stops);
    }
}
