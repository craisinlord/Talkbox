package com.craisinlord.talkbox.core.client.editor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

final class TextDraft {
    static final int MAX_STEPS = 100;
    static final long GROUP_MS = 800L;

    private final Deque<String> undo = new ArrayDeque<>();
    private final Deque<String> redo = new ArrayDeque<>();
    private String base;
    private String text;
    private long typedAt = Long.MIN_VALUE / 2;

    TextDraft(String base) {
        this.base = Objects.requireNonNull(base, "base");
        this.text = base;
    }

    String text() {
        return text;
    }

    boolean dirty() {
        return !text.equals(base);
    }

    boolean type(String next, long now) {
        if (next.equals(text)) {
            return false;
        }
        if (now - typedAt > GROUP_MS || undo.isEmpty()) {
            undo.push(text);
            if (undo.size() > MAX_STEPS) {
                undo.removeLast();
            }
        }
        typedAt = now;
        redo.clear();
        text = next;
        return true;
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    boolean undo() {
        return move(undo, redo);
    }

    boolean redo() {
        return move(redo, undo);
    }

    private boolean move(Deque<String> from, Deque<String> to) {
        if (from.isEmpty()) {
            return false;
        }
        to.push(text);
        text = from.pop();
        typedAt = Long.MIN_VALUE / 2;
        return true;
    }

    void saved(String saved) {
        base = saved;
        if (text.equals(saved)) {
            undo.clear();
            redo.clear();
        }
    }

    void baseline(String current) {
        if (!dirty()) {
            if (!text.equals(current)) {
                undo.clear();
                redo.clear();
            }
            text = current;
        }
        base = current;
    }
}
