package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.RunningActions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public final class ActionRunner {
    public sealed interface Outcome {
        Outcome COMPLETED = new Completed();
        Outcome ENDED = new Ended();

        record Completed() implements Outcome {}

        record Paused(ActionResult reason, ActionCursor resumeAt) implements Outcome {
            public Paused {
                Objects.requireNonNull(reason, "reason");
                Objects.requireNonNull(resumeAt, "resumeAt");
            }
        }

        record Ended() implements Outcome {}
    }

    private ActionRunner() {}

    public static Outcome run(List<Action> actions, ActionContext ctx) {
        return resume(ActionCursor.start(actions), ctx);
    }

    public static Outcome resume(ActionCursor cursor, ActionContext ctx) {
        Deque<ActionCursor.Frame> stack = new ArrayDeque<>(cursor.frames());
        while (!stack.isEmpty()) {
            ActionCursor.Frame frame = stack.pop();
            if (frame.isExhausted()) {
                continue;
            }
            Action action = frame.actions().get(frame.next());
            stack.push(frame.advance());
            if (action instanceof CompositeAction composite) {
                stack.push(new ActionCursor.Frame(composite.steps(), 0));
                continue;
            }
            ActionResult result = RunningActions.execute(action, ctx);
            if (result instanceof ActionResult.EndConversation) {
                return Outcome.ENDED;
            }
            if (isPause(result)) {
                return new Outcome.Paused(result, snapshot(stack));
            }
        }
        return Outcome.COMPLETED;
    }

    public static boolean runToEnd(List<Action> actions, ActionContext ctx) {
        Outcome outcome = run(actions, ctx);
        while (outcome instanceof Outcome.Paused paused) {
            outcome = resume(paused.resumeAt(), ctx);
        }
        return outcome instanceof Outcome.Ended;
    }

    private static boolean isPause(ActionResult result) {
        if (result instanceof ActionResult.WaitTicks wait) {
            return wait.ticks() > 0;
        }
        return result instanceof ActionResult.AwaitEvent;
    }

    private static ActionCursor snapshot(Deque<ActionCursor.Frame> stack) {
        List<ActionCursor.Frame> frames = new ArrayList<>(stack.size());
        for (ActionCursor.Frame frame : stack) {
            if (!frame.isExhausted()) {
                frames.add(frame);
            }
        }
        return frames.isEmpty() ? ActionCursor.FINISHED : new ActionCursor(frames);
    }
}
