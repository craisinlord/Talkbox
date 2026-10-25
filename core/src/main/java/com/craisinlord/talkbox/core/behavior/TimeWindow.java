package com.craisinlord.talkbox.core.behavior;

import com.craisinlord.talkbox.core.logic.builtin.TimeCondition;

public record TimeWindow(int from, int to, String period) {

    public TimeWindow {
        if (from < 0 || from >= DayTime.DAY_LENGTH || to < 0 || to >= DayTime.DAY_LENGTH) {
            throw new IllegalArgumentException("time bounds must be within 0..23999");
        }
    }

    public static TimeWindow of(TimeCondition.Period period) {
        TimeCondition condition = TimeCondition.of(period);
        return new TimeWindow(condition.from(), condition.to(), period.serializedName());
    }

    public boolean isAllDay() {
        return from == to;
    }

    public boolean contains(int timeOfDay) {
        if (from == to) {
            return true;
        }
        return from < to ? timeOfDay >= from && timeOfDay < to : timeOfDay >= from || timeOfDay < to;
    }

    public boolean covers(TimeWindow other) {
        if (isAllDay()) {
            return true;
        }
        if (other.isAllDay()) {
            return false;
        }
        int length = other.length();
        for (int i = 0; i < length; i++) {
            if (!contains((other.from + i) % DayTime.DAY_LENGTH)) {
                return false;
            }
        }
        return true;
    }

    public int length() {
        return from == to ? DayTime.DAY_LENGTH : Math.floorMod(to - from, DayTime.DAY_LENGTH);
    }

    @Override
    public String toString() {
        return period != null ? period : from + "-" + to;
    }
}
