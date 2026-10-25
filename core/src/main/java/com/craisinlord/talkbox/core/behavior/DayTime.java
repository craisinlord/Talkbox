package com.craisinlord.talkbox.core.behavior;

public final class DayTime {
    public static final int DAY_LENGTH = 24_000;
    public static final int DAYS_PER_WEEK = 7;
    private static final int TICKS_PER_HOUR = 1_000;
    private static final int MINUTES_PER_HOUR = 60;
    private static final int SIX_AM = 6_000;

    private DayTime() {}

    public static int parseClock(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Missing time");
        }
        String trimmed = text.trim();
        int colon = trimmed.indexOf(':');
        if (colon < 1 || colon != trimmed.lastIndexOf(':') || trimmed.length() - colon - 1 != 2 || colon > 2) {
            throw new IllegalArgumentException("Expected HH:MM but found '" + text + "'");
        }
        int hours;
        int minutes;
        try {
            hours = Integer.parseInt(trimmed.substring(0, colon));
            minutes = Integer.parseInt(trimmed.substring(colon + 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected HH:MM but found '" + text + "'");
        }
        if (hours < 0 || hours > 23 || minutes < 0 || minutes > 59) {
            throw new IllegalArgumentException("Time '" + text + "' is out of range (00:00 to 23:59)");
        }
        return fromClock(hours, minutes);
    }

    public static int fromClock(int hours, int minutes) {
        return Math.floorMod(hours * TICKS_PER_HOUR + minutes * TICKS_PER_HOUR / MINUTES_PER_HOUR - SIX_AM, DAY_LENGTH);
    }

    public static int fromTicks(long ticks) {
        if (ticks < 0 || ticks > DAY_LENGTH) {
            throw new IllegalArgumentException("Expected a day time between 0 and " + DAY_LENGTH + " but found " + ticks);
        }
        return (int) (ticks % DAY_LENGTH);
    }

    public static int timeOfDay(long dayTime) {
        return (int) Math.floorMod(dayTime, (long) DAY_LENGTH);
    }

    public static int weekday(long day) {
        return (int) Math.floorMod(day, (long) DAYS_PER_WEEK);
    }
}
