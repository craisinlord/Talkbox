package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.platform.TbLog;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

final class Reactions {
    static final int MAX_DEPTH = 16;
    static final int MAX_PER_TURN = 8_192;
    static final int MAX_WAITING = 65_536;

    private record Reaction(String what, int depth, Runnable body) {}

    private final TbLog log;
    private Deque<Reaction> waiting = new ArrayDeque<>();
    private int held;
    private int open;
    private int hard;
    private boolean draining;
    private int depth;
    private int ran;
    private long turn;
    private boolean warned;

    Reactions(TbLog log) {
        this.log = Objects.requireNonNull(log, "log");
    }

    long turn() {
        return open > 0 || draining ? turn : -1L;
    }

    int waiting() {
        return held;
    }

    void turn(Runnable body) {
        hard++;
        try {
            looseTurn(body);
        } finally {
            hard--;
            drainWhenClosed();
        }
    }

    void looseTurn(Runnable body) {
        if (open == 0 && !draining) {
            turn++;
            ran = 0;
        }
        open++;
        try {
            body.run();
        } finally {
            open--;
            drainWhenClosed();
        }
    }

    void settle() {
        if (hard == 0 && open + (draining ? 1 : 0) > 0 && !waiting.isEmpty()) {
            drain();
        }
    }

    void post(String what, Runnable body) {
        if (depth >= MAX_DEPTH) {
            warn(what, "changes keep causing each other");
            return;
        }
        if (held >= MAX_WAITING) {
            warn(what, "too many are waiting");
            return;
        }
        waiting.add(new Reaction(what, depth + 1, body));
        held++;
        if (open == 0 && !draining) {
            looseTurn(() -> {});
        }
    }

    void tick() {
        warned = false;
        if (!waiting.isEmpty()) {
            looseTurn(() -> {});
        }
    }

    void clear() {
        waiting.clear();
        held = 0;
    }

    private void drainWhenClosed() {
        if (open == 0 && hard == 0 && !draining) {
            drain();
        }
    }

    private void drain() {
        boolean outer = draining;
        draining = true;
        try {
            while (!waiting.isEmpty() && ran < MAX_PER_TURN) {
                Reaction next = waiting.poll();
                held--;
                ran++;
                run(next);
            }
        } finally {
            draining = outer;
        }
    }

    private void run(Reaction reaction) {
        Deque<Reaction> siblings = waiting;
        int outerDepth = depth;
        waiting = new ArrayDeque<>();
        depth = reaction.depth();
        try {
            reaction.body().run();
        } catch (RuntimeException e) {
            log.error("Talkbox " + reaction.what() + " failed", e);
        } finally {
            depth = outerDepth;
            siblings.addAll(waiting);
            waiting = siblings;
        }
    }

    private void warn(String what, String why) {
        if (!warned) {
            warned = true;
            log.warn("Talkbox skipped a " + what + ": " + why);
        }
    }
}
