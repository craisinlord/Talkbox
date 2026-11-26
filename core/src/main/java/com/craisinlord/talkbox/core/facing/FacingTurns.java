package com.craisinlord.talkbox.core.facing;

import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FacingTurns {
    private static final class Turn {
        private final NpcHandle npc;
        private final Facing target;
        private Facing from;
        private long start;
        private long duration;

        private Turn(NpcHandle npc, Facing target) {
            this.npc = npc;
            this.target = target;
        }
    }

    private final Map<String, Turn> turns = new LinkedHashMap<>();

    public void accept(NpcHandle npc, Facing target) {
        turns.remove(npc.handle());
        turns.put(npc.handle(), new Turn(npc, target));
    }

    public boolean isEmpty() {
        return turns.isEmpty();
    }

    public List<NpcHandle> active() {
        List<NpcHandle> npcs = new ArrayList<>(turns.size());
        turns.values().forEach(turn -> npcs.add(turn.npc));
        return npcs;
    }

    public Optional<Facing> advance(NpcHandle npc, Facing current, long nowMillis) {
        Turn turn = turns.get(npc.handle());
        if (turn == null) {
            return Optional.empty();
        }
        if (turn.from == null) {
            turn.from = current;
            turn.start = nowMillis;
            turn.duration = FacingMath.turnMillis(current, turn.target);
        }
        float progress = (nowMillis - turn.start) / (float) turn.duration;
        if (progress >= 1f) {
            turns.remove(npc.handle());
        }
        return Optional.of(FacingMath.between(turn.from, turn.target, progress));
    }

    public Optional<Facing> finish(NpcHandle npc) {
        Turn turn = turns.remove(npc.handle());
        return turn == null ? Optional.empty() : Optional.of(turn.target);
    }

    public void clear() {
        turns.clear();
    }
}
