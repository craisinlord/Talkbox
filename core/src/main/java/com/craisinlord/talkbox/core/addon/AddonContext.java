package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.logic.TalkboxActionContext;
import com.craisinlord.talkbox.core.api.logic.TalkboxContext;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

class AddonContext implements TalkboxContext {
    private final EvalContext context;

    AddonContext(EvalContext context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @Override
    public UUID player() {
        return context.playerId();
    }

    @Override
    public String playerName() {
        return context.playerName();
    }

    @Override
    public Optional<TbId> npc() {
        return context.npcId();
    }

    @Override
    public Optional<TbId> dialogue() {
        return context.dialogueId();
    }

    @Override
    public long gameTime() {
        return context.gameTime();
    }

    @Override
    public RandomGenerator random() {
        return context.random();
    }

    @Override
    public Optional<Value> variable(String name) {
        return context.variables().find(ref(name));
    }

    @Override
    public boolean flag(String name) {
        return variable(name).map(Value::asBoolean).orElse(false);
    }

    @Override
    public QuestState questState(TbId quest) {
        return context.quests().state(quest);
    }

    @Override
    public int questCompletions(TbId quest) {
        return context.quests().timesCompleted(quest);
    }

    @Override
    public int countItems(TbId item) {
        return context.world().countItems(ItemMatcher.item(item));
    }

    @Override
    public Optional<Double> affinity(TbId npc) {
        return context.relationships().available() ? Optional.of(context.relationships().affinity(npc)) : Optional.empty();
    }

    @Override
    public Optional<Double> reputation(TbId faction) {
        return context.relationships().available() ? Optional.of(context.relationships().reputation(faction)) : Optional.empty();
    }

    @Override
    public Optional<TbId> dimension() {
        return Optional.ofNullable(context.world().dimension());
    }

    @Override
    public long dayTime() {
        return context.world().dayTime();
    }

    @Override
    public long day() {
        return context.world().day();
    }

    EvalContext unwrap() {
        return context;
    }

    static VariableRef ref(String name) {
        return VariableRef.parse(name, VariableScope.PLAYER);
    }

    static class Acting extends AddonContext implements TalkboxActionContext {
        private final ActionContext context;

        Acting(ActionContext context) {
            super(context);
            this.context = context;
        }

        @Override
        ActionContext unwrap() {
            return context;
        }

        @Override
        public void setVariable(String name, Value value) {
            context.variables().set(ref(name), Objects.requireNonNull(value, "value"));
        }

        @Override
        public void removeVariable(String name) {
            context.variables().remove(ref(name));
        }

        @Override
        public void giveItem(TbId item, int count, boolean toast) {
            context.itemsReceived(context.effects().giveItem(ItemStackSpec.of(item, count)), toast);
        }

        @Override
        public int takeItems(TbId item, int count) {
            return context.effects().takeItems(ItemMatcher.item(item), count);
        }

        @Override
        public void playSound(TbId sound, float volume, float pitch) {
            context.effects().playSound(sound, volume, pitch);
        }

        @Override
        public void runCommand(String command, boolean asPlayer) {
            context.effects().runCommand(command, asPlayer);
        }

        @Override
        public boolean startQuest(TbId quest) {
            return context.questControl().start(quest);
        }
    }
}
