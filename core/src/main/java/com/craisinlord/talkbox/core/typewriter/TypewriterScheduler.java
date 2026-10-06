package com.craisinlord.talkbox.core.typewriter;

import com.craisinlord.talkbox.core.markup.MarkupValues;
import com.craisinlord.talkbox.core.text.StyledText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class TypewriterScheduler {
    static final String PAUSE_TAG = "pause";
    static final String SPEED_TAG = "speed";
    static final String NOSKIP_TAG = "noskip";
    static final String FIXED_ATTRIBUTE = "fixed";

    private final StyledText styled;
    private final TypewriterSettings settings;
    private final String text;
    private final int length;

    private TypewriterScheduler(StyledText styled, TypewriterSettings settings) {
        this.styled = styled;
        this.settings = settings;
        this.text = styled.text();
        this.length = text.length();
    }

    static RevealSchedule compute(StyledText styled, TypewriterSettings settings) {
        return new TypewriterScheduler(styled, settings).compute();
    }

    private RevealSchedule compute() {
        double player = settings.speedMultiplier();
        double baseDelay = 1000.0 / settings.charsPerSecond();
        double[] rangeSpeed = rangeSpeeds();
        PunctuationClass[] punctuation = PunctuationAnalyzer.pausesBefore(text, settings.punctuation());
        List<StyledText.Event> events = new ArrayList<>(styled.events());
        events.sort((a, b) -> Integer.compare(a.index(), b.index()));
        int[] reveal = new int[length];
        List<TimedEvent> timed = new ArrayList<>(events.size());
        double cursor = 0;
        int nextEvent = 0;
        for (int i = 0; i <= length; i++) {
            if (i > 0 && i < length) {
                if (!Graphemes.continuesCluster(text, i)) {
                    cursor += scaled(baseDelay, player * rangeSpeed[i]);
                }
                PunctuationClass pause = punctuation[i];
                if (pause != null) {
                    cursor += scaled(settings.punctuation().millisFor(pause), player * rangeSpeed[i - 1]);
                }
            }
            while (nextEvent < events.size() && events.get(nextEvent).index() == i) {
                StyledText.Event event = events.get(nextEvent++);
                timed.add(new TimedEvent(event, toMillis(cursor)));
                if (PAUSE_TAG.equals(event.tag())) {
                    cursor += authorPause(event, player);
                }
            }
            if (i < length) {
                reveal[i] = toMillis(cursor);
            }
        }
        return new RevealSchedule(styled, settings, reveal, timed, noskipWindows(reveal), toMillis(cursor));
    }

    private double[] rangeSpeeds() {
        double[] speeds = new double[length];
        Arrays.fill(speeds, 1.0);
        for (StyledText.Span span : styled.spans()) {
            if (!SPEED_TAG.equals(span.tag())) {
                continue;
            }
            double factor = Math.max(0, MarkupValues.numberOr(span.value(), 1.0));
            for (int i = span.start(); i < span.end(); i++) {
                speeds[i] *= factor;
            }
        }
        return speeds;
    }

    private double authorPause(StyledText.Event event, double player) {
        double millis = settings.namedPauses().seconds(event.value()).orElse(0) * 1000.0;
        if (MarkupValues.isTrue(event.attributes().get(FIXED_ATTRIBUTE))) {
            return millis;
        }
        return scaled(millis, player);
    }

    private List<TimeWindow> noskipWindows(int[] reveal) {
        List<TimeWindow> windows = new ArrayList<>();
        for (StyledText.Span span : styled.spans()) {
            int end = span.end();
            if (!NOSKIP_TAG.equals(span.tag()) || end <= span.start()) {
                continue;
            }
            int startMs = span.start() > 0 ? reveal[span.start() - 1] : 0;
            int endMs = reveal[end - 1];
            if (endMs > startMs) {
                windows.add(new TimeWindow(startMs, endMs));
            }
        }
        windows.sort((a, b) -> Integer.compare(a.startMs(), b.startMs()));
        List<TimeWindow> merged = new ArrayList<>(windows.size());
        for (TimeWindow window : windows) {
            int last = merged.size() - 1;
            if (last >= 0 && window.startMs() <= merged.get(last).endMs()) {
                TimeWindow previous = merged.get(last);
                merged.set(last, new TimeWindow(previous.startMs(), Math.max(previous.endMs(), window.endMs())));
            } else {
                merged.add(window);
            }
        }
        return merged;
    }

    private static double scaled(double millis, double speedFactor) {
        if (millis <= 0 || speedFactor <= 0 || Double.isInfinite(speedFactor)) {
            return 0;
        }
        return millis / speedFactor;
    }

    private static int toMillis(double millis) {
        return (int) Math.min(Integer.MAX_VALUE, Math.round(millis));
    }
}
