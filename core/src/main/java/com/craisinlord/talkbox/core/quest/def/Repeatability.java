package com.craisinlord.talkbox.core.quest.def;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;
import java.util.Optional;

public record Repeatability(boolean repeatable, Cooldown cooldown, long ticks, QuestClock clock, int resetHour, int limit) {
    public static final long TICKS_PER_DAY = 24000L;
    public static final int MAX_RESET_HOUR = 23;
    public static final Repeatability NEVER = new Repeatability(false, Cooldown.NONE, 0);
    public static final Repeatability ALWAYS = new Repeatability(true, Cooldown.NONE, 0);

    public enum Cooldown {
        NONE,
        DAILY,
        WEEKLY,
        TICKS;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Cooldown> byName(String name) {
            for (Cooldown cooldown : values()) {
                if (cooldown.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                    return Optional.of(cooldown);
                }
            }
            return Optional.empty();
        }
    }

    public record Now(long gameTime, long realTime, long day, long dayTime) {}

    public record Completion(long gameTime, long realTime, long day) {
        public static final Completion NONE = new Completion(-1, -1, -1);

        public boolean exists() {
            return gameTime >= 0 || realTime >= 0;
        }
    }

    public Repeatability {
        cooldown = cooldown == null ? Cooldown.NONE : cooldown;
        clock = clock == null ? QuestClock.GAME : clock;
        if (ticks < 0) {
            throw new IllegalArgumentException("ticks must be >= 0");
        }
        if (resetHour < 0 || resetHour > MAX_RESET_HOUR) {
            throw new IllegalArgumentException("resetHour must be 0-23");
        }
        if (limit < 0) {
            throw new IllegalArgumentException("limit must be >= 0");
        }
    }

    public Repeatability(boolean repeatable, Cooldown cooldown, long ticks) {
        this(repeatable, cooldown, ticks, QuestClock.GAME, 0, 0);
    }

    public static Repeatability daily() {
        return new Repeatability(true, Cooldown.DAILY, 0);
    }

    public static Repeatability weekly() {
        return new Repeatability(true, Cooldown.WEEKLY, 0);
    }

    public static Repeatability everyTicks(long ticks) {
        return new Repeatability(true, Cooldown.TICKS, ticks);
    }

    public Repeatability withClock(QuestClock value, int hour) {
        return new Repeatability(repeatable, cooldown, ticks, value, hour, limit);
    }

    public Repeatability withLimit(int value) {
        return new Repeatability(repeatable, cooldown, ticks, clock, resetHour, value);
    }

    public boolean limitReached(int timesCompleted) {
        return limit > 0 && timesCompleted >= limit;
    }

    public long readyAt(long lastCompletion) {
        if (lastCompletion < 0) {
            return 0;
        }
        switch (cooldown) {
            case DAILY:
                return nextBoundary(lastCompletion, TICKS_PER_DAY);
            case WEEKLY:
                return nextBoundary(lastCompletion, TICKS_PER_DAY * 7);
            case TICKS:
                return lastCompletion + ticks;
            default:
                return lastCompletion;
        }
    }

    public boolean isReady(long lastCompletion, long now) {
        return repeatable && now >= readyAt(lastCompletion);
    }

    public long remainingMillis(Completion last, Now now) {
        long nowGame = now.gameTime();
        long nowReal = now.realTime();
        long nowDay = now.day();
        if (!repeatable || cooldown == Cooldown.NONE || !last.exists()) {
            return 0;
        }
        if (clock == QuestClock.REAL) {
            if (last.realTime() < 0) {
                return 0;
            }
            return Math.max(0, realReadyAt(last.realTime()) - nowReal);
        }
        if (cooldown != Cooldown.TICKS && last.day() >= 0 && nowDay >= last.day()) {
            long period = cooldown == Cooldown.WEEKLY ? 7 : 1;
            long readyDay = Math.floorDiv(last.day(), period) * period + period;
            if (nowDay >= readyDay) {
                return 0;
            }
            long dayTicks = Math.floorMod(now.dayTime(), TICKS_PER_DAY);
            long ticksLeft = (readyDay - nowDay) * TICKS_PER_DAY - dayTicks;
            return Math.max(1, ticksLeft) * QuestClock.MILLIS_PER_TICK;
        }
        if (last.gameTime() < 0) {
            return 0;
        }
        return Math.max(0, readyAt(last.gameTime()) - nowGame) * QuestClock.MILLIS_PER_TICK;
    }

    public boolean isReady(Completion last, Now now) {
        return repeatable && remainingMillis(last, now) <= 0;
    }

    public long realReadyAt(long lastMillis) {
        switch (cooldown) {
            case TICKS:
                return lastMillis + ticks;
            case DAILY:
            case WEEKLY:
                return nextReset(lastMillis);
            default:
                return lastMillis;
        }
    }

    private long nextReset(long lastMillis) {
        ZonedDateTime last = Instant.ofEpochMilli(lastMillis).atZone(ZoneOffset.UTC);
        LocalDate day = last.toLocalDate();
        ZonedDateTime reset = day.atTime(resetHour, 0).atZone(ZoneOffset.UTC);
        if (cooldown == Cooldown.WEEKLY) {
            reset = reset.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            if (!reset.isAfter(last)) {
                reset = reset.plusWeeks(1);
            }
        } else if (!reset.isAfter(last)) {
            reset = reset.plusDays(1);
        }
        return reset.toInstant().toEpochMilli();
    }

    private static long nextBoundary(long time, long period) {
        return Math.floorDiv(time, period) * period + period;
    }
}
