package com.craisinlord.talkbox.core.quest.def;

import java.util.Objects;

public record TimeLimit(long amount, QuestClock clock) {
    public TimeLimit {
        Objects.requireNonNull(clock, "clock");
        if (amount <= 0) {
            throw new IllegalArgumentException("a time limit must be positive");
        }
    }

    public static TimeLimit gameTicks(long ticks) {
        return new TimeLimit(ticks, QuestClock.GAME);
    }

    public static TimeLimit realMillis(long millis) {
        return new TimeLimit(millis, QuestClock.REAL);
    }

    public long millis() {
        return clock == QuestClock.GAME ? amount * QuestClock.MILLIS_PER_TICK : amount;
    }

    public long remaining(long startedGame, long startedReal, long nowGame, long nowReal) {
        if (clock == QuestClock.GAME) {
            return (startedGame + amount - nowGame) * QuestClock.MILLIS_PER_TICK;
        }
        return startedReal + amount - nowReal;
    }

    public boolean expired(long startedGame, long startedReal, long nowGame, long nowReal) {
        return remaining(startedGame, startedReal, nowGame, nowReal) <= 0;
    }
}
