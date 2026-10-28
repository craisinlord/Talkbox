package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import java.util.Objects;

public record ObjectiveLine(String key, TextSource label, int progress, int required, boolean done, boolean optional, boolean active,
        String group, boolean bonus, boolean waypoint) {
    public ObjectiveLine {
        Objects.requireNonNull(key, "key");
        label = label == null ? TextSource.EMPTY : label;
    }

    public ObjectiveLine(String key, TextSource label, int progress, int required, boolean done, boolean optional, boolean active) {
        this(key, label, progress, required, done, optional, active, null, false, false);
    }

    public String format(String resolvedLabel) {
        return QuestDelta.Objective.format(resolvedLabel, progress, required);
    }
}
