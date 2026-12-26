package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.battle.BattleAccess;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.server.NpcDirector;
import com.craisinlord.talkbox.core.behavior.server.NpcStatus;
import com.craisinlord.talkbox.core.construct.BuildControl;
import com.craisinlord.talkbox.core.construct.BuildView;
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
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

final class PlayerContext implements ActionContext {
    private final UUID player;
    private final String playerName;
    private final TbId npc;
    private final Variables variables;
    private final MemoryView memory;
    private final OnlinePlayer quests;
    private final WorldView world;
    private final WorldEffects effects;
    private final RandomGenerator random;
    private final LongSupplier clock;
    private final NpcDirector director;
    private final Function<TbId, Optional<NpcStatus>> status;
    private final RelationshipView relationships;
    private final RelationshipControl relationshipControl;
    private final ResumeAccess resumes;
    private final BiConsumer<List<ReceivedItem>, Boolean> received;
    private final Predicate<TbId> alive;
    private final BattleAccess battles;
    private final BuildControl builds;
    private final BuildView buildView;

    PlayerContext(UUID player, String playerName, TbId npc, Variables variables, MemoryView memory, OnlinePlayer quests,
            WorldView world, WorldEffects effects, RandomGenerator random, LongSupplier clock, NpcDirector director,
            Function<TbId, Optional<NpcStatus>> status, RelationshipView relationships, RelationshipControl relationshipControl,
            ResumeAccess resumes, BiConsumer<List<ReceivedItem>, Boolean> received, Predicate<TbId> alive, BattleAccess battles,
            BuildControl builds, BuildView buildView) {
        this.player = Objects.requireNonNull(player, "player");
        this.playerName = playerName == null ? "" : playerName;
        this.npc = npc;
        this.variables = Objects.requireNonNull(variables, "variables");
        this.memory = Objects.requireNonNull(memory, "memory");
        this.quests = Objects.requireNonNull(quests, "quests");
        this.world = world == null ? NullWorld.INSTANCE : world;
        this.effects = effects == null ? NullWorld.INSTANCE : effects;
        this.random = Objects.requireNonNull(random, "random");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.director = director == null ? NpcDirector.NONE : director;
        this.status = status == null ? id -> Optional.empty() : status;
        this.relationships = relationships == null ? RelationshipView.NONE : relationships;
        this.relationshipControl = relationshipControl == null ? RelationshipControl.NONE : relationshipControl;
        this.resumes = resumes == null ? ResumeAccess.NONE : resumes;
        this.received = received == null ? (items, toast) -> {} : received;
        this.alive = alive == null ? id -> true : alive;
        this.battles = battles == null ? BattleAccess.NONE : battles;
        this.builds = builds == null ? BuildControl.NONE : builds;
        this.buildView = buildView == null ? BuildView.NONE : buildView;
    }

    @Override
    public BuildControl builds() {
        return builds;
    }

    @Override
    public BuildView buildView() {
        return buildView;
    }

    @Override
    public BattleAccess battles() {
        return battles;
    }

    @Override
    public UUID playerId() {
        return player;
    }

    @Override
    public String playerName() {
        return playerName;
    }

    @Override
    public Optional<TbId> npcId() {
        return Optional.ofNullable(npc);
    }

    @Override
    public Optional<TbId> dialogueId() {
        return Optional.empty();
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
        return quests.quests();
    }

    @Override
    public WorldView world() {
        return world;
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
        return effects;
    }

    @Override
    public void itemsReceived(List<ReceivedItem> items, boolean toast) {
        received.accept(items, toast);
    }

    @Override
    public QuestControl questControl() {
        return quests.quests();
    }

    @Override
    public NpcDirector npcDirector() {
        return director;
    }

    @Override
    public Optional<NpcStatus> npcStatus(TbId npcId) {
        return status.apply(npcId);
    }

    @Override
    public boolean npcAlive(TbId npcId) {
        return alive.test(npcId);
    }

    @Override
    public RelationshipView relationships() {
        return relationships;
    }

    @Override
    public RelationshipControl relationshipControl() {
        return relationshipControl;
    }

    @Override
    public ResumeAccess resumes() {
        return resumes;
    }
}
