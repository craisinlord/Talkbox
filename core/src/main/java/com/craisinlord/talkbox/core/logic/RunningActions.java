package com.craisinlord.talkbox.core.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RunningActions {
    private static final ThreadLocal<List<UUID>> PLAYERS = ThreadLocal.withInitial(ArrayList::new);

    private RunningActions() {}

    public static ActionResult execute(Action action, ActionContext ctx) {
        List<UUID> players = PLAYERS.get();
        players.add(ctx.playerId());
        try {
            return action.execute(ctx);
        } finally {
            players.remove(players.size() - 1);
        }
    }

    public static boolean isRunningFor(UUID player) {
        return PLAYERS.get().contains(player);
    }
}
