package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Locale;

public sealed interface QuestChange {
    TbId quest();

    record Started(TbId quest, String stage) implements QuestChange {}

    record StageChanged(TbId quest, String from, String to) implements QuestChange {}

    record ObjectiveProgressed(TbId quest, String objective, int previous, int progress, int required) implements QuestChange {
        public boolean completed() {
            return previous < required && progress >= required;
        }
    }

    record Completed(TbId quest) implements QuestChange {}

    record TurnedIn(TbId quest, int timesCompleted) implements QuestChange {
        public boolean repeat() {
            return timesCompleted > 1;
        }
    }

    record Failed(TbId quest, Reason reason) implements QuestChange {}

    record Reset(TbId quest) implements QuestChange {}

    record Abandoned(TbId quest) implements QuestChange {}

    record TrackingChanged(TbId quest, boolean tracked) implements QuestChange {}

    enum Reason {
        REQUESTED,
        CONDITION,
        TIME_LIMIT;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
