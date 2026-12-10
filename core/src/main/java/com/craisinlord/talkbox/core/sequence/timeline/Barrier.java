package com.craisinlord.talkbox.core.sequence.timeline;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;

public record Barrier(int index, Kind kind, int track, TimePoint start, double timeout, TbId event, int step, List<Integer> tracks,
        double staticTime) {

    public enum Kind { EVENT, INPUT, ARRIVAL, TRACKS, STEP, DIALOGUE }

    public Barrier {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(start, "start");
        tracks = List.copyOf(tracks);
        timeout = Math.max(0, timeout);
    }

    public boolean isStatic() {
        return !Double.isNaN(staticTime);
    }

    public boolean hasTimeout() {
        return timeout > 0;
    }

    Barrier withStaticTime(double time) {
        return new Barrier(index, kind, track, start, timeout, event, step, tracks, time);
    }
}
