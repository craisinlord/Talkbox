package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.quest.objective.ObjectiveLogic;
import java.util.List;
import java.util.Objects;

public record ObjectiveDefinition(
        String key,
        TbId type,
        TextSource label,
        int required,
        boolean optional,
        ObjectiveLogic logic,
        String group,
        List<Action> bonus,
        WaypointSpec waypoint) {
    public ObjectiveDefinition {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(logic, "logic");
        label = label == null ? TextSource.EMPTY : label;
        bonus = bonus == null ? List.of() : List.copyOf(bonus);
        if (required < 1) {
            throw new IllegalArgumentException("required must be >= 1");
        }
        if (group != null && optional) {
            throw new IllegalArgumentException("a grouped objective cannot be optional");
        }
    }

    public ObjectiveDefinition(String key, TbId type, TextSource label, int required, boolean optional, ObjectiveLogic logic) {
        this(key, type, label, required, optional, logic, null, List.of(), null);
    }

    public boolean isDone(int progress) {
        return progress >= required;
    }

    public int clamp(int progress) {
        return Math.max(0, Math.min(required, progress));
    }

    public boolean grouped() {
        return group != null;
    }

    public boolean hasBonus() {
        return !bonus.isEmpty();
    }
}
