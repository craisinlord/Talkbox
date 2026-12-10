package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Objects;

public record Entry(String key, Condition condition, boolean fallback, int priority, int weight, Target target, Marker marker) {
    public enum Marker {
        NONE,
        QUEST,
        TURN_IN
    }

    public Entry {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(target, "target");
        condition = condition == null ? Condition.ALWAYS : condition;
        weight = Math.max(0, weight);
        marker = marker == null ? Marker.NONE : marker;
    }

    public Entry(String key, Condition condition, boolean fallback, int priority, int weight, Target target) {
        this(key, condition, fallback, priority, weight, target, Marker.NONE);
    }

    public int specificity() {
        return fallback ? 0 : condition.specificity();
    }
}
