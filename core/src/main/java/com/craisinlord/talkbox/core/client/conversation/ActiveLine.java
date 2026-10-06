package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.typewriter.BlipSchedule;
import com.craisinlord.talkbox.core.typewriter.RevealSchedule;
import com.craisinlord.talkbox.core.typewriter.ScheduleCursor;

final class ActiveLine {
    static final long NOT_SET = Long.MIN_VALUE;

    private final LineRequest request;
    private final SpeakerDefinition speaker;
    private final ColorResolver colors;
    private final RevealSchedule schedule;
    private final BlipSchedule blips;
    private final ScheduleCursor cursor;
    private final RevealTimes revealTimes;
    private final LayoutCache layout = new LayoutCache();
    private SpeakerPresentation presentation;
    private long startMs = NOT_SET;
    private long completedAtMs = NOT_SET;

    ActiveLine(LineRequest request, SpeakerDefinition speaker, SpeakerPresentation presentation, ColorResolver colors,
            RevealSchedule schedule, BlipSchedule blips) {
        this.request = request;
        this.speaker = speaker;
        this.presentation = presentation;
        this.colors = colors;
        this.schedule = schedule;
        this.blips = blips;
        this.cursor = schedule.cursor(blips);
        this.revealTimes = this::revealTime;
    }

    void advance(long nowMs, LinePlayback playback) {
        int time = timeAt(nowMs);
        playback.begin(time, false);
        cursor.advanceTo(time, playback);
        noteCompletion(nowMs);
    }

    boolean skip(long nowMs, LinePlayback playback) {
        int time = Math.max(timeAt(nowMs), cursor.timeMs());
        int target = schedule.skipTarget(time);
        if (target <= time && !schedule.isCompleteAt(time)) {
            return false;
        }
        startMs = nowMs - target;
        playback.begin(target, true);
        cursor.advanceTo(target, playback);
        noteCompletion(nowMs);
        return true;
    }

    TextLayout layout(LayoutOptions options, GlyphMetrics metrics) {
        return layout.get(schedule.text(), options, colors, metrics);
    }

    TextLayout currentLayout() {
        return layout.current();
    }

    int layoutBuilds() {
        return layout.builds();
    }

    void changeMood(String mood) {
        String normalized = mood == null || mood.isEmpty() ? null : mood;
        presentation = presentation.withMood(normalized, speaker.portraits().textureFor(normalized));
    }

    LineRequest request() {
        return request;
    }

    SpeakerDefinition speaker() {
        return speaker;
    }

    SpeakerPresentation presentation() {
        return presentation;
    }

    StyledText text() {
        return schedule.text();
    }

    RevealSchedule schedule() {
        return schedule;
    }

    BlipSchedule blips() {
        return blips;
    }

    RevealTimes revealTimes() {
        return revealTimes;
    }

    int length() {
        return schedule.length();
    }

    int timeMs() {
        return cursor.timeMs();
    }

    int revealedCount() {
        return cursor.revealedCount();
    }

    boolean isComplete() {
        return cursor.isComplete();
    }

    boolean hasStarted() {
        return startMs != NOT_SET;
    }

    long completedAtMs() {
        return completedAtMs;
    }

    boolean inNoskip() {
        return !cursor.isComplete() && schedule.isInNoskip(cursor.timeMs());
    }

    private int timeAt(long nowMs) {
        if (startMs == NOT_SET) {
            startMs = nowMs;
        }
        long elapsed = nowMs - startMs;
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, elapsed));
    }

    private void noteCompletion(long nowMs) {
        if (completedAtMs == NOT_SET && cursor.isComplete()) {
            completedAtMs = nowMs;
        }
    }

    private long revealTime(int charIndex) {
        return charIndex >= 0 && charIndex < schedule.length()
                ? schedule.revealTimeMs(charIndex)
                : RevealTimes.ALREADY_REVEALED;
    }
}
