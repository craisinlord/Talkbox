package com.craisinlord.talkbox.core.typewriter;

import com.craisinlord.talkbox.core.text.StyledText;

import java.util.List;
import java.util.Objects;

public final class RevealSchedule {
    private final StyledText text;
    private final TypewriterSettings settings;
    private final int[] revealMs;
    private final List<TimedEvent> events;
    private final List<TimeWindow> noskipWindows;
    private final int totalDurationMs;

    RevealSchedule(StyledText text, TypewriterSettings settings, int[] revealMs, List<TimedEvent> events,
                   List<TimeWindow> noskipWindows, int totalDurationMs) {
        this.text = text;
        this.settings = settings;
        this.revealMs = revealMs;
        this.events = List.copyOf(events);
        this.noskipWindows = List.copyOf(noskipWindows);
        this.totalDurationMs = totalDurationMs;
    }

    public static RevealSchedule compute(StyledText text, TypewriterSettings settings) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(settings, "settings");
        return TypewriterScheduler.compute(text, settings);
    }

    public StyledText text() {
        return text;
    }

    public TypewriterSettings settings() {
        return settings;
    }

    public int length() {
        return revealMs.length;
    }

    public int revealTimeMs(int index) {
        return revealMs[index];
    }

    public List<TimedEvent> events() {
        return events;
    }

    public List<TimeWindow> noskipWindows() {
        return noskipWindows;
    }

    public int totalDurationMs() {
        return totalDurationMs;
    }

    public boolean isCompleteAt(int timeMs) {
        return timeMs >= totalDurationMs;
    }

    public int revealedCountAt(int timeMs) {
        int low = 0;
        int high = revealMs.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (revealMs[mid] <= timeMs) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    public boolean isInNoskip(int timeMs) {
        for (TimeWindow window : noskipWindows) {
            if (window.contains(timeMs)) {
                return true;
            }
        }
        return false;
    }

    public int skipTarget(int timeMs) {
        if (timeMs >= totalDurationMs) {
            return Math.max(timeMs, totalDurationMs);
        }
        for (int i = 0; i < noskipWindows.size(); i++) {
            TimeWindow window = noskipWindows.get(i);
            if (window.endMs() > timeMs) {
                return Math.max(timeMs, window.startMs());
            }
        }
        return totalDurationMs;
    }

    public ScheduleCursor cursor() {
        return new ScheduleCursor(this, BlipSchedule.EMPTY);
    }

    public ScheduleCursor cursor(BlipSchedule blips) {
        return new ScheduleCursor(this, blips);
    }
}
