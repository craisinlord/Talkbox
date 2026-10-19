package com.craisinlord.talkbox.core.sequence.timeline;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.Side;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

public record Timeline(SequenceDefinition definition, List<TimedStep> steps, List<Barrier> barriers, List<TimePoint> trackEnds,
        boolean autoReleaseCamera, List<Issue> issues) {

    public enum Severity { ERROR, WARNING, INFO }

    public record Issue(Severity severity, int track, int step, String message) {
        public Issue {
            Objects.requireNonNull(severity, "severity");
            Objects.requireNonNull(message, "message");
        }
    }

    public Timeline {
        Objects.requireNonNull(definition, "definition");
        steps = List.copyOf(steps);
        barriers = List.copyOf(barriers);
        trackEnds = List.copyOf(trackEnds);
        issues = List.copyOf(issues);
    }

    public TbId id() {
        return definition.id();
    }

    public List<TimedStep> serverSteps() {
        return steps.stream().filter(s -> s.side() == Side.SERVER).toList();
    }

    public List<TimedStep> clientCues() {
        return steps.stream().filter(s -> s.side() == Side.CLIENT).toList();
    }

    public List<TimedStep> track(int track) {
        return steps.stream().filter(s -> s.track() == track).toList();
    }

    public double staticTime(TimePoint point) {
        if (point.fromStart()) {
            return point.offset();
        }
        double anchor = barriers.get(point.anchor()).staticTime();
        return Double.isNaN(anchor) ? Double.NaN : anchor + point.offset();
    }

    public double staticStart(TimedStep step) {
        return staticTime(step.start());
    }

    public OptionalDouble duration() {
        double max = 0;
        for (TimePoint end : trackEnds) {
            double time = staticTime(end);
            if (Double.isNaN(time)) {
                return OptionalDouble.empty();
            }
            max = Math.max(max, time);
        }
        return OptionalDouble.of(max);
    }

    public boolean isOpenEnded() {
        return duration().isEmpty();
    }

    public boolean hasErrors() {
        return issues.stream().anyMatch(i -> i.severity() == Severity.ERROR);
    }
}
