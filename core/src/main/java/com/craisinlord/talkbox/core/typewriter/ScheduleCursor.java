package com.craisinlord.talkbox.core.typewriter;

import java.util.List;
import java.util.Objects;

public final class ScheduleCursor {
    private static final long NOTHING = Long.MAX_VALUE;

    private final RevealSchedule schedule;
    private final List<TimedEvent> events;
    private final List<Blip> blips;
    private int nextChar;
    private int nextEvent;
    private int nextBlip;
    private int timeMs = -1;
    private boolean complete;

    ScheduleCursor(RevealSchedule schedule, BlipSchedule blips) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.events = schedule.events();
        this.blips = Objects.requireNonNull(blips, "blips").blips();
    }

    public void advanceTo(int targetMs, ScheduleListener listener) {
        if (targetMs < timeMs) {
            return;
        }
        timeMs = targetMs;
        if (complete) {
            return;
        }
        while (true) {
            long eventKey = nextEvent < events.size() ? orderKey(events.get(nextEvent).index(), 0) : NOTHING;
            long charKey = nextChar < schedule.length() ? orderKey(nextChar, 1) : NOTHING;
            long blipKey = nextBlip < blips.size() ? orderKey(blips.get(nextBlip).charIndex(), 2) : NOTHING;
            if (eventKey <= charKey && eventKey <= blipKey && eventKey != NOTHING) {
                TimedEvent event = events.get(nextEvent);
                if (event.timeMs() > timeMs) {
                    break;
                }
                nextEvent++;
                listener.onEvent(event);
            } else if (charKey <= blipKey && charKey != NOTHING) {
                int revealTime = schedule.revealTimeMs(nextChar);
                if (revealTime > timeMs) {
                    break;
                }
                listener.onReveal(nextChar++, revealTime);
            } else if (blipKey != NOTHING) {
                Blip blip = blips.get(nextBlip);
                if (blip.timeMs() > timeMs) {
                    break;
                }
                nextBlip++;
                listener.onBlip(blip);
            } else {
                break;
            }
        }
        if (!complete && timeMs >= schedule.totalDurationMs() && nextEvent >= events.size()
                && nextChar >= schedule.length() && nextBlip >= blips.size()) {
            complete = true;
            listener.onComplete(schedule.totalDurationMs());
        }
    }

    public void reset() {
        nextChar = 0;
        nextEvent = 0;
        nextBlip = 0;
        timeMs = -1;
        complete = false;
    }

    public RevealSchedule schedule() {
        return schedule;
    }

    public int timeMs() {
        return Math.max(timeMs, 0);
    }

    public int revealedCount() {
        return nextChar;
    }

    public boolean isComplete() {
        return complete;
    }

    private static long orderKey(int index, int phase) {
        return (long) index * 3 + phase;
    }
}
