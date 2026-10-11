package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.logic.Action;
import java.util.List;
import java.util.Objects;

public record ActionCursor(List<Frame> frames) {
    public static final ActionCursor FINISHED = new ActionCursor(List.of());

    public record Frame(List<Action> actions, int next) {
        public Frame {
            actions = List.copyOf(actions);
            if (next < 0 || next > actions.size()) {
                throw new IllegalArgumentException("next must be within 0.." + actions.size());
            }
        }

        public boolean isExhausted() {
            return next >= actions.size();
        }

        public Frame advance() {
            return new Frame(actions, next + 1);
        }
    }

    public ActionCursor {
        Objects.requireNonNull(frames, "frames");
        frames = List.copyOf(frames);
    }

    public static ActionCursor start(List<Action> actions) {
        return actions.isEmpty() ? FINISHED : new ActionCursor(List.of(new Frame(actions, 0)));
    }

    public boolean isFinished() {
        for (Frame frame : frames) {
            if (!frame.isExhausted()) {
                return false;
            }
        }
        return true;
    }

    public int remainingSteps() {
        int total = 0;
        for (Frame frame : frames) {
            total += frame.actions().size() - frame.next();
        }
        return total;
    }
}
