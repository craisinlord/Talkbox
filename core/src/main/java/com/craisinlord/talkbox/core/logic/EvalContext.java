package com.craisinlord.talkbox.core.logic;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.battle.BattleAccess;
import com.craisinlord.talkbox.core.behavior.server.NpcStatus;
import com.craisinlord.talkbox.core.construct.BuildView;
import com.craisinlord.talkbox.core.quest.QuestView;
import com.craisinlord.talkbox.core.relationship.server.RelationshipView;
import com.craisinlord.talkbox.core.runtime.resume.ResumeAccess;
import com.craisinlord.talkbox.core.state.MemoryView;
import com.craisinlord.talkbox.core.state.Variables;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

public interface EvalContext {
    UUID playerId();

    String playerName();

    Optional<TbId> npcId();

    Optional<TbId> dialogueId();

    Variables variables();

    MemoryView memory();

    QuestView quests();

    WorldView world();

    RandomGenerator random();

    long gameTime();

    default Optional<NpcStatus> npcStatus() {
        return npcStatus(null);
    }

    default Optional<NpcStatus> npcStatus(TbId npc) {
        return Optional.empty();
    }

    default boolean npcAlive(TbId npc) {
        return true;
    }

    default RelationshipView relationships() {
        return RelationshipView.NONE;
    }

    default BuildView buildView() {
        return BuildView.NONE;
    }

    default ResumeAccess resumes() {
        return ResumeAccess.NONE;
    }

    default BattleAccess battles() {
        return BattleAccess.NONE;
    }
}
