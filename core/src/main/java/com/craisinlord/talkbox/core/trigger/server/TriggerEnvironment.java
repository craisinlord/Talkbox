package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.EvalContext;
import java.util.Collection;
import java.util.UUID;

public interface TriggerEnvironment {
    long gameTime();

    long day(UUID player);

    Collection<UUID> audience();

    boolean canReceive(UUID player);

    EvalContext context(UUID player, TbId npc);

    TriggerMemory memory(UUID player);

    TriggerMemory worldMemory();

    void memoryChanged(UUID playerOrNull);

    boolean isQueued(UUID player, String source);

    boolean npcNearby(UUID player, TbId npc);

    TriggerLaunch.Outcome submit(TriggerLaunch launch);

    void setDead(UUID player, boolean dead);

    default boolean leaving(UUID player) {
        return false;
    }

    default boolean inside(UUID player, String structure) {
        return true;
    }

    default boolean alive(UUID player) {
        return true;
    }

    default void fired(UUID player, TbId set, String trigger) {}

    default void debug(String message) {}

    default void turn(Runnable body) {
        body.run();
    }

    default long turnId() {
        return -1L;
    }
}
