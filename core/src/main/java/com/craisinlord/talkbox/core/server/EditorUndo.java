package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

final class EditorUndo {
    static final int MAX_STEPS = 50;

    record Step(EditorFiles.Target target, boolean datapack, String before, String after, String revisionBefore, String revisionAfter) {
        Step inverse() {
            return new Step(target, datapack, after, before, revisionAfter, null);
        }
    }

    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    void saved(Step step) {
        redo.clear();
        push(undo, step);
    }

    Optional<Step> undo() {
        return Optional.ofNullable(undo.peek()).map(Step::inverse);
    }

    Optional<Step> redo() {
        return Optional.ofNullable(redo.peek()).map(Step::inverse);
    }

    void undone(Step done) {
        undo.poll();
        push(redo, done);
    }

    void redone(Step done) {
        redo.poll();
        push(undo, done);
    }

    void clear() {
        undo.clear();
        redo.clear();
    }

    private static void push(Deque<Step> stack, Step step) {
        stack.push(step);
        if (stack.size() > MAX_STEPS) {
            stack.removeLast();
        }
    }
}
