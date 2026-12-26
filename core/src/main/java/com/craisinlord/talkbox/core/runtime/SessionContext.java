package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.battle.BattleAccess;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.server.NpcDirector;
import com.craisinlord.talkbox.core.construct.BuildControl;
import com.craisinlord.talkbox.core.construct.BuildView;
import com.craisinlord.talkbox.core.behavior.server.NpcStatus;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.quest.QuestControl;
import com.craisinlord.talkbox.core.quest.QuestView;
import com.craisinlord.talkbox.core.relationship.server.RelationshipControl;
import com.craisinlord.talkbox.core.relationship.server.RelationshipView;
import com.craisinlord.talkbox.core.runtime.resume.ResumeAccess;
import com.craisinlord.talkbox.core.state.MemoryView;
import com.craisinlord.talkbox.core.state.Variables;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

final class SessionContext implements ActionContext {
    private final ActionContext base;
    private final Variables variables;
    private final MemoryView memory;
    private final RandomGenerator random;
    private final Supplier<TbId> dialogue;
    private final LongSupplier clock;

    SessionContext(ActionContext base, Variables variables, MemoryView memory, RandomGenerator random, Supplier<TbId> dialogue, LongSupplier clock) {
        this.base = base;
        this.variables = variables;
        this.memory = memory;
        this.random = random;
        this.dialogue = dialogue;
        this.clock = clock;
    }

    @Override
    public UUID playerId() {
        return base.playerId();
    }

    @Override
    public String playerName() {
        return base.playerName();
    }

    @Override
    public Optional<TbId> npcId() {
        return base.npcId();
    }

    @Override
    public Optional<TbId> dialogueId() {
        return Optional.ofNullable(dialogue.get());
    }

    @Override
    public Variables variables() {
        return variables;
    }

    @Override
    public MemoryView memory() {
        return memory;
    }

    @Override
    public QuestView quests() {
        return base.quests();
    }

    @Override
    public WorldView world() {
        return base.world();
    }

    @Override
    public RandomGenerator random() {
        return random;
    }

    @Override
    public long gameTime() {
        return clock.getAsLong();
    }

    @Override
    public WorldEffects effects() {
        return base.effects();
    }

    @Override
    public void itemsReceived(List<ReceivedItem> items, boolean toast) {
        base.itemsReceived(items, toast);
    }

    @Override
    public QuestControl questControl() {
        return base.questControl();
    }

    @Override
    public BuildControl builds() {
        return base.builds();
    }

    @Override
    public BuildView buildView() {
        return base.buildView();
    }

    @Override
    public NpcDirector npcDirector() {
        return base.npcDirector();
    }

    @Override
    public Optional<NpcStatus> npcStatus(TbId npc) {
        return base.npcStatus(npc);
    }

    @Override
    public boolean npcAlive(TbId npc) {
        return base.npcAlive(npc);
    }

    @Override
    public RelationshipView relationships() {
        return base.relationships();
    }

    @Override
    public RelationshipControl relationshipControl() {
        return base.relationshipControl();
    }

    @Override
    public ResumeAccess resumes() {
        return base.resumes();
    }

    @Override
    public BattleAccess battles() {
        return base.battles();
    }
}
