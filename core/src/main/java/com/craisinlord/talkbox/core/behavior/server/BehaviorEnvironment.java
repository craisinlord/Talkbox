package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

public interface BehaviorEnvironment {
    record NpcClock(int timeOfDay, long day, Predicate<Condition> test) {}

    MotionStage stage();

    long gameTime();

    Optional<BehaviorPlan> plan(TbId npc);

    boolean exists(NpcHandle npc);

    NpcClock clock(NpcHandle npc);

    boolean playerNear(NpcHandle npc, Vec3 at, double range);

    boolean isOnline(UUID player);

    void emote(NpcHandle npc, String emote, int ticks);

    void signal(DirectiveSignal signal);

    BehaviorMemory memory();

    void memoryChanged();

    RandomGenerator random();

    default void debug(String message) {}

    default void allyEngaged(NpcHandle npc, UUID player, double distance) {}

    default void allyEnded(NpcHandle npc) {}

    default boolean isFighting(NpcHandle npc) {
        return false;
    }

    default boolean travel(NpcHandle npc, TbId dimension, Vec3 pos) {
        return false;
    }
}
