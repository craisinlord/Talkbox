package com.craisinlord.talkbox.core.server;

final class UpdatePacer {
    static final int BURST = 6;
    static final int REFILL_TICKS = 5;

    private int credits = BURST;
    private long refilledAt = Long.MIN_VALUE;

    boolean take(long now) {
        if (refilledAt == Long.MIN_VALUE || now < refilledAt) {
            refilledAt = now;
        }
        long earned = (now - refilledAt) / REFILL_TICKS;
        if (earned > 0) {
            credits = (int) Math.min(BURST, credits + earned);
            refilledAt += earned * REFILL_TICKS;
        }
        if (credits == 0) {
            return false;
        }
        credits--;
        return true;
    }
}
