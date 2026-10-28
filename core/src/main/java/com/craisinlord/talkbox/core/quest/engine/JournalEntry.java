package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.api.QuestState;
import java.util.List;
import java.util.Objects;

public record JournalEntry(
        TbId quest,
        TextSource title,
        TextSource description,
        String category,
        TbId icon,
        QuestState state,
        String stage,
        TextSource stageText,
        List<ObjectiveLine> objectives,
        boolean tracked,
        TbId turnInNpc,
        int timesCompleted,
        List<GroupLine> groups,
        String failReason,
        boolean abandonable,
        String repeat,
        int repeatLimit) {
    public record GroupLine(String key, TextSource label, int need, int done) {
        public GroupLine {
            Objects.requireNonNull(key, "key");
            label = label == null ? TextSource.EMPTY : label;
        }

        public boolean satisfied() {
            return done >= need;
        }
    }

    public JournalEntry(TbId quest, TextSource title, TextSource description, String category, TbId icon, QuestState state, String stage,
            TextSource stageText, List<ObjectiveLine> objectives, boolean tracked, TbId turnInNpc, int timesCompleted) {
        this(quest, title, description, category, icon, state, stage, stageText, objectives, tracked, turnInNpc, timesCompleted, List.of(),
                null, false, null, 0);
    }

    public JournalEntry {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(state, "state");
        title = title == null ? TextSource.EMPTY : title;
        description = description == null ? TextSource.EMPTY : description;
        stageText = stageText == null ? TextSource.EMPTY : stageText;
        objectives = objectives == null ? List.of() : List.copyOf(objectives);
        groups = groups == null ? List.of() : List.copyOf(groups);
    }

    public boolean readyToTurnIn() {
        return state == QuestState.COMPLETED;
    }

    public boolean isOpen() {
        return state == QuestState.ACTIVE || state == QuestState.COMPLETED;
    }
}
