package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.event.QuestChangeKind;
import com.craisinlord.talkbox.core.quest.engine.QuestChange;
import java.util.Optional;

public final class QuestChanges {
    private QuestChanges() {}

    public static Optional<QuestChangeKind> kind(QuestChange change) {
        if (change instanceof QuestChange.Started) {
            return Optional.of(QuestChangeKind.STARTED);
        }
        if (change instanceof QuestChange.StageChanged) {
            return Optional.of(QuestChangeKind.STAGE_CHANGED);
        }
        if (change instanceof QuestChange.ObjectiveProgressed) {
            return Optional.of(QuestChangeKind.OBJECTIVE_PROGRESSED);
        }
        if (change instanceof QuestChange.Completed) {
            return Optional.of(QuestChangeKind.COMPLETED);
        }
        if (change instanceof QuestChange.TurnedIn) {
            return Optional.of(QuestChangeKind.TURNED_IN);
        }
        if (change instanceof QuestChange.Failed) {
            return Optional.of(QuestChangeKind.FAILED);
        }
        if (change instanceof QuestChange.Reset) {
            return Optional.of(QuestChangeKind.RESET);
        }
        if (change instanceof QuestChange.Abandoned) {
            return Optional.of(QuestChangeKind.ABANDONED);
        }
        return Optional.empty();
    }
}
