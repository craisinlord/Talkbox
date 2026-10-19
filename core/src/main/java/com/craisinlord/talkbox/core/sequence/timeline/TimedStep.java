package com.craisinlord.talkbox.core.sequence.timeline;

import com.craisinlord.talkbox.core.sequence.SequenceEnums.Side;
import com.craisinlord.talkbox.core.sequence.StepAction;
import java.util.Objects;

public record TimedStep(int index, int track, int stepIndex, TimePoint start, double duration, StepAction action, int barrier) {
    public static final int NO_BARRIER = -1;

    public TimedStep {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(action, "action");
        duration = Math.max(0, duration);
    }

    public Side side() {
        return action.side();
    }

    public boolean hasBarrier() {
        return barrier != NO_BARRIER;
    }
}
