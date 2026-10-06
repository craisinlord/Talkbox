package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.List;
import java.util.Objects;

public record Choice(
        String key,
        TextSource text,
        Condition condition,
        boolean showLocked,
        TextSource lockedHint,
        Target target,
        List<Action> actions,
        boolean dimWhenTaken,
        boolean once) {
    public Choice {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(target, "target");
        condition = condition == null ? Condition.ALWAYS : condition;
        actions = actions == null ? List.of() : List.copyOf(actions);
    }
}
