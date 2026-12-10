package com.craisinlord.talkbox.core.sequence.timeline;

import com.craisinlord.talkbox.core.sequence.SequenceDefinition;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Track;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.Side;
import com.craisinlord.talkbox.core.sequence.StepAction;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline.Issue;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline.Severity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class TimelineCompiler {
    private static final double EPSILON = 1e-6;

    private final SequenceDefinition definition;
    private final List<TimedStep> steps = new ArrayList<>();
    private final List<Barrier> barriers = new ArrayList<>();
    private final List<TimePoint> trackEnds = new ArrayList<>();
    private final List<Issue> issues = new ArrayList<>();

    private TimelineCompiler(SequenceDefinition definition) {
        this.definition = definition;
    }

    public static Timeline compile(SequenceDefinition definition) {
        return new TimelineCompiler(definition).run();
    }

    private Timeline run() {
        List<Track> tracks = definition.tracks();
        for (int t = 0; t < tracks.size(); t++) {
            compileTrack(t, tracks.get(t));
        }
        findDeadlocks();
        resolveStatic();
        checkCameraOverlaps();
        boolean autoRelease = checkCameraRelease();
        return new Timeline(definition, steps, barriers, trackEnds, autoRelease, issues);
    }

    private void compileTrack(int trackIndex, Track track) {
        int anchor = TimePoint.START;
        double cursor = 0;
        double segmentEnd = 0;
        for (int i = 0; i < track.steps().size(); i++) {
            Step step = track.steps().get(i);
            StepAction action = step.action();
            if (step.at() != null && step.at() < 0) {
                issues.add(new Issue(Severity.ERROR, trackIndex, i, "\"at\" must not be negative (" + step.at() + ")"));
            }
            if (action.duration() < 0) {
                issues.add(new Issue(Severity.ERROR, trackIndex, i, "Durations must not be negative (" + action.duration() + ")"));
            }
            double start = step.at() != null ? Math.max(0, step.at()) : cursor;
            TimePoint point = new TimePoint(anchor, start);
            Optional<StepAction.Pause> pause = action.pause();
            if (pause.isPresent()) {
                if (step.async()) {
                    issues.add(new Issue(Severity.WARNING, trackIndex, i, "\"async\" is ignored on a " + action.type() + " that waits"));
                }
                int barrierIndex = barriers.size();
                int stepIndex = action.side() == Side.CONTROL ? -1 : steps.size();
                barriers.add(barrierFor(barrierIndex, trackIndex, i, point, pause.get(), stepIndex));
                if (stepIndex >= 0) {
                    steps.add(new TimedStep(stepIndex, trackIndex, i, point, 0, action, barrierIndex));
                }
                anchor = barrierIndex;
                cursor = 0;
                segmentEnd = 0;
                continue;
            }
            double duration = Math.max(0, action.duration());
            if (action.side() != Side.CONTROL) {
                steps.add(new TimedStep(steps.size(), trackIndex, i, point, duration, action, TimedStep.NO_BARRIER));
            }
            double end = start + duration;
            segmentEnd = Math.max(segmentEnd, end);
            cursor = step.async() ? start : end;
        }
        trackEnds.add(new TimePoint(anchor, Math.max(cursor, segmentEnd)));
    }

    private Barrier barrierFor(int index, int track, int stepIndex, TimePoint start, StepAction.Pause pause, int timedStep) {
        List<Integer> targets = pause.kind() == Barrier.Kind.TRACKS ? targets(track, stepIndex, pause.tracks()) : List.of();
        return new Barrier(index, pause.kind(), track, start, pause.timeout(), pause.event(), timedStep, targets, Double.NaN);
    }

    private List<Integer> targets(int track, int stepIndex, List<String> names) {
        List<Integer> targets = new ArrayList<>();
        if (names.isEmpty()) {
            for (int t = 0; t < definition.tracks().size(); t++) {
                if (t != track) {
                    targets.add(t);
                }
            }
        } else {
            for (String name : names) {
                int target = definition.trackIndex(name);
                if (target < 0) {
                    issues.add(new Issue(Severity.ERROR, track, stepIndex, "Unknown track '" + name + "'"));
                } else if (target == track) {
                    issues.add(new Issue(Severity.ERROR, track, stepIndex, "A track cannot wait for itself"));
                } else if (!targets.contains(target)) {
                    targets.add(target);
                }
            }
        }
        return targets;
    }

    private List<Integer> dependencies(Barrier barrier) {
        List<Integer> deps = new ArrayList<>();
        if (!barrier.start().fromStart()) {
            deps.add(barrier.start().anchor());
        }
        if (barrier.kind() == Barrier.Kind.TRACKS) {
            for (int track : barrier.tracks()) {
                TimePoint end = trackEnds.get(track);
                if (!end.fromStart()) {
                    deps.add(end.anchor());
                }
            }
        }
        return deps;
    }

    private void findDeadlocks() {
        int[] state = new int[barriers.size()];
        for (int i = 0; i < barriers.size(); i++) {
            if (state[i] == 0 && visit(i, state)) {
                Barrier b = barriers.get(i);
                issues.add(new Issue(Severity.ERROR, b.track(), -1, "Tracks wait for each other in a cycle; the sequence can never finish"));
                return;
            }
        }
    }

    private boolean visit(int index, int[] state) {
        state[index] = 1;
        for (int dep : dependencies(barriers.get(index))) {
            if (state[dep] == 1 || state[dep] == 0 && visit(dep, state)) {
                return true;
            }
        }
        state[index] = 2;
        return false;
    }

    private void resolveStatic() {
        double[] memo = new double[barriers.size()];
        Arrays.fill(memo, Double.NEGATIVE_INFINITY);
        boolean[] visiting = new boolean[barriers.size()];
        for (int i = 0; i < barriers.size(); i++) {
            barrierTime(i, memo, visiting);
        }
        for (int i = 0; i < barriers.size(); i++) {
            barriers.set(i, barriers.get(i).withStaticTime(memo[i]));
        }
    }

    private double barrierTime(int index, double[] memo, boolean[] visiting) {
        if (memo[index] != Double.NEGATIVE_INFINITY) {
            return memo[index];
        }
        if (visiting[index]) {
            return Double.NaN;
        }
        visiting[index] = true;
        Barrier barrier = barriers.get(index);
        double result = Double.NaN;
        if (barrier.kind() == Barrier.Kind.TRACKS) {
            result = pointTime(barrier.start(), memo, visiting);
            for (int track : barrier.tracks()) {
                double end = pointTime(trackEnds.get(track), memo, visiting);
                result = Double.isNaN(end) ? Double.NaN : Math.max(result, end);
            }
        }
        visiting[index] = false;
        memo[index] = result;
        return result;
    }

    private double pointTime(TimePoint point, double[] memo, boolean[] visiting) {
        if (point.fromStart()) {
            return point.offset();
        }
        double anchor = barrierTime(point.anchor(), memo, visiting);
        return Double.isNaN(anchor) ? Double.NaN : anchor + point.offset();
    }

    private void checkCameraOverlaps() {
        for (int t = 0; t < definition.tracks().size(); t++) {
            TimedStep previous = null;
            for (TimedStep step : steps) {
                if (step.track() != t || !(step.action() instanceof StepAction.CameraKey || step.action() instanceof StepAction.CameraOrbit)) {
                    continue;
                }
                if (previous != null && previous.start().anchor() == step.start().anchor()
                        && step.start().offset() < previous.start().offset() + previous.duration() - EPSILON) {
                    issues.add(new Issue(Severity.WARNING, t, step.stepIndex(),
                            "Camera key starts before the previous camera key on this track has finished"));
                }
                previous = step;
            }
        }
    }

    private boolean checkCameraRelease() {
        TimedStep last = null;
        double lastTime = Double.NEGATIVE_INFINITY;
        for (TimedStep step : steps) {
            if (!(step.action() instanceof StepAction.CameraKey) && !(step.action() instanceof StepAction.CameraOrbit)
                    && !(step.action() instanceof StepAction.CameraRelease)) {
                continue;
            }
            double time = staticTime(step.start());
            double order = Double.isNaN(time) ? Double.MAX_VALUE : time;
            if (last == null || order >= lastTime) {
                last = step;
                lastTime = order;
            }
        }
        if (last == null || last.action() instanceof StepAction.CameraRelease) {
            return false;
        }
        issues.add(new Issue(Severity.INFO, last.track(), last.stepIndex(),
                "The sequence does not end with camera_release; the camera is released automatically when it ends"));
        return true;
    }

    private double staticTime(TimePoint point) {
        if (point.fromStart()) {
            return point.offset();
        }
        return barriers.get(point.anchor()).staticTime() + point.offset();
    }
}
