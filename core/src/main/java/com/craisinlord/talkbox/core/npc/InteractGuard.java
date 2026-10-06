package com.craisinlord.talkbox.core.npc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class InteractGuard {
    public static final int WINDOW_TICKS = 8;

    private final Map<UUID, Integer> talkedAt = new HashMap<>();

    public void talked(UUID player, int tick) {
        talkedAt.put(player, tick);
    }

    public boolean blocks(UUID player, int tick) {
        Integer at = talkedAt.get(player);
        if (at == null) {
            return false;
        }
        if (tick >= at && tick - at <= WINDOW_TICKS) {
            return true;
        }
        talkedAt.remove(player);
        return false;
    }

    public void forget(UUID player) {
        talkedAt.remove(player);
    }

    public void clear() {
        talkedAt.clear();
    }
}
