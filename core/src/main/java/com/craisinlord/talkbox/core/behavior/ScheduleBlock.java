package com.craisinlord.talkbox.core.behavior;

import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Objects;
import java.util.Set;

public record ScheduleBlock(String id, TimeWindow window, Set<Integer> days, PlaceRef at, Activity activity, Condition when, int priority,
        boolean implicit) {
    public static final String SLEEP_ID = "sleep";
    public static final int SLEEP_PRIORITY = -1;

    public ScheduleBlock {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(window, "window");
        days = days == null ? Set.of() : Set.copyOf(days);
        at = at == null ? PlaceRef.HOME : at;
        when = when == null ? Condition.ALWAYS : when;
    }

    public boolean activeOn(long day) {
        return days.isEmpty() || days.contains(DayTime.weekday(day));
    }

    public boolean coversDaysOf(ScheduleBlock other) {
        return days.isEmpty() || !other.days.isEmpty() && days.containsAll(other.days);
    }

    public boolean unconditional() {
        return when == Condition.ALWAYS;
    }
}
