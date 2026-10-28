package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToIntFunction;

public record QuestStage(
        String key,
        TextSource journal,
        List<ObjectiveDefinition> objectives,
        StageOrder order,
        List<Action> onComplete,
        List<StageBranch> next,
        boolean finalStage,
        List<ObjectiveGroup> groups,
        Condition failIf,
        TimeLimit timeLimit,
        List<Action> onFail) {
    public QuestStage {
        Objects.requireNonNull(key, "key");
        journal = journal == null ? TextSource.EMPTY : journal;
        objectives = objectives == null ? List.of() : List.copyOf(objectives);
        order = order == null ? StageOrder.ANY_ORDER : order;
        onComplete = onComplete == null ? List.of() : List.copyOf(onComplete);
        next = next == null ? List.of() : List.copyOf(next);
        groups = groups == null ? List.of() : List.copyOf(groups);
        onFail = onFail == null ? List.of() : List.copyOf(onFail);
    }

    public QuestStage(String key, TextSource journal, List<ObjectiveDefinition> objectives, StageOrder order, List<Action> onComplete,
            List<StageBranch> next, boolean finalStage) {
        this(key, journal, objectives, order, onComplete, next, finalStage, List.of(), null, null, List.of());
    }

    public Optional<ObjectiveDefinition> objective(String objectiveKey) {
        return objectives.stream().filter(o -> o.key().equals(objectiveKey)).findFirst();
    }

    public Optional<ObjectiveGroup> group(String groupKey) {
        return groups.stream().filter(g -> g.key().equals(groupKey)).findFirst();
    }

    public List<ObjectiveDefinition> members(String groupKey) {
        return objectives.stream().filter(o -> groupKey.equals(o.group())).toList();
    }

    public int groupDone(String groupKey, ToIntFunction<String> progress) {
        int done = 0;
        for (ObjectiveDefinition objective : objectives) {
            if (groupKey.equals(objective.group()) && objective.isDone(progress.applyAsInt(objective.key()))) {
                done++;
            }
        }
        return done;
    }

    public boolean groupSatisfied(String groupKey, ToIntFunction<String> progress) {
        Optional<ObjectiveGroup> group = group(groupKey);
        return group.isPresent() && groupDone(groupKey, progress) >= group.get().need();
    }

    public boolean accepts(int index, ToIntFunction<String> progress) {
        if (order == StageOrder.ANY_ORDER) {
            return true;
        }
        for (int i = 0; i < index && i < objectives.size(); i++) {
            ObjectiveDefinition earlier = objectives.get(i);
            if (earlier.optional()) {
                continue;
            }
            if (earlier.grouped()) {
                ObjectiveDefinition current = objectives.get(Math.min(index, objectives.size() - 1));
                if (!earlier.group().equals(current.group()) && !groupSatisfied(earlier.group(), progress)) {
                    return false;
                }
                continue;
            }
            if (!earlier.isDone(progress.applyAsInt(earlier.key()))) {
                return false;
            }
        }
        return true;
    }

    public boolean needed(ObjectiveDefinition objective, ToIntFunction<String> progress) {
        if (objective.optional() || objective.isDone(progress.applyAsInt(objective.key()))) {
            return false;
        }
        return !objective.grouped() || !groupSatisfied(objective.group(), progress);
    }

    public boolean hasRequiredObjectives() {
        return !groups.isEmpty() || objectives.stream().anyMatch(o -> !o.optional());
    }

    public boolean isComplete(ToIntFunction<String> progress) {
        if (!hasRequiredObjectives()) {
            return false;
        }
        for (ObjectiveDefinition objective : objectives) {
            if (!objective.optional() && !objective.grouped() && !objective.isDone(progress.applyAsInt(objective.key()))) {
                return false;
            }
        }
        for (ObjectiveGroup group : groups) {
            if (groupDone(group.key(), progress) < group.need()) {
                return false;
            }
        }
        return true;
    }

    public boolean hasTimeLimit() {
        return timeLimit != null;
    }
}
