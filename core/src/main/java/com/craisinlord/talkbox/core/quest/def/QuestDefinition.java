package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.quest.engine.QuestGuard;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record QuestDefinition(
        int format,
        TbId id,
        TextSource title,
        TextSource description,
        String category,
        TbId icon,
        TbId giver,
        TbId turnIn,
        List<TbId> requires,
        Condition prerequisites,
        List<QuestStage> stages,
        List<Action> rewards,
        List<RewardGroup> rewardChoices,
        Repeatability repeat,
        Condition failWhen,
        TimeLimit timeLimit,
        boolean hiddenUntilStarted,
        boolean autoComplete,
        boolean trackOnStart,
        List<Action> onFail,
        boolean retry,
        boolean abandonable,
        List<Action> onAbandon) {
    public static final int CURRENT_FORMAT = 1;
    public static final String DEFAULT_CATEGORY = "main";

    public QuestDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(title, "title");
        description = description == null ? TextSource.EMPTY : description;
        category = category == null || category.isEmpty() ? DEFAULT_CATEGORY : category;
        requires = requires == null ? List.of() : List.copyOf(requires);
        prerequisites = prerequisites == null ? Condition.ALWAYS : prerequisites;
        stages = List.copyOf(stages);
        if (stages.isEmpty()) {
            throw new IllegalArgumentException("a quest needs at least one stage");
        }
        rewards = rewards == null ? List.of() : List.copyOf(rewards);
        rewardChoices = rewardChoices == null ? List.of() : List.copyOf(rewardChoices);
        repeat = repeat == null ? Repeatability.NEVER : repeat;
        onFail = onFail == null ? List.of() : List.copyOf(onFail);
        onAbandon = onAbandon == null ? List.of() : List.copyOf(onAbandon);
    }

    public QuestStage firstStage() {
        return stages.get(0);
    }

    public Optional<QuestStage> stage(String key) {
        if (key == null) {
            return Optional.empty();
        }
        return stages.stream().filter(s -> s.key().equals(key)).findFirst();
    }

    public Optional<ObjectiveDefinition> objective(String key) {
        for (QuestStage stage : stages) {
            Optional<ObjectiveDefinition> found = stage.objective(key);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    public Optional<RewardGroup> rewardGroup(String key) {
        return rewardChoices.stream().filter(g -> g.key().equals(key)).findFirst();
    }

    public Optional<String> nextStage(String from, EvalContext ctx) {
        Optional<QuestStage> current = stage(from);
        if (current.isEmpty()) {
            return Optional.empty();
        }
        for (StageBranch branch : current.get().next()) {
            if (QuestGuard.passes(id, branch.when(), ctx)) {
                return branch.target();
            }
        }
        if (current.get().finalStage()) {
            return Optional.empty();
        }
        int index = stages.indexOf(current.get());
        return index + 1 < stages.size() ? Optional.of(stages.get(index + 1).key()) : Optional.empty();
    }

    public boolean hasTimeLimit() {
        return timeLimit != null;
    }

    public long timeLimitTicks() {
        return timeLimit != null && timeLimit.clock() == QuestClock.GAME ? timeLimit.amount() : 0;
    }

    public boolean hasTimers() {
        return timeLimit != null || stages.stream().anyMatch(QuestStage::hasTimeLimit);
    }

    public boolean hasBonusObjectives() {
        return stages.stream().anyMatch(s -> s.objectives().stream().anyMatch(ObjectiveDefinition::hasBonus));
    }
}
