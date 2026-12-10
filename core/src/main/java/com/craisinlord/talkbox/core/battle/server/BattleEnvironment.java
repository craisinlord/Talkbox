package com.craisinlord.talkbox.core.battle.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.behavior.server.MotionStage;
import com.craisinlord.talkbox.core.combat.CombatStage;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.EvalContext;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

public interface BattleEnvironment {
    long gameTime();

    CombatStage combat();

    MotionStage motion();

    boolean isOnline(UUID player);

    Optional<BattleDefinition> battle(TbId id);

    Optional<NpcDefinition> npc(TbId id);

    EvalContext context(UUID player);

    void launch(UUID player, Target target);

    void post(UUID player, TbId event);

    void bark(UUID player, String entity, TbId npc, TbId event);

    BattleMemory memory();

    void memoryChanged();

    RandomGenerator random();

    default void ordersChanged(UUID player) {}

    default boolean alreadyAlly(UUID player, TbId npc) {
        return false;
    }

    default void sideChanged(TbId npc) {}

    default void debug(String message) {}
}
