package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Objects;
import java.util.Optional;

public record StageBranch(Condition when, String stage) {
    public StageBranch {
        Objects.requireNonNull(when, "when");
    }

    public static StageBranch toStage(Condition when, String stage) {
        return new StageBranch(when, Objects.requireNonNull(stage, "stage"));
    }

    public static StageBranch completeQuest(Condition when) {
        return new StageBranch(when, null);
    }

    public boolean completesQuest() {
        return stage == null;
    }

    public Optional<String> target() {
        return Optional.ofNullable(stage);
    }
}
