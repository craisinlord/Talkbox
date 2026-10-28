package com.craisinlord.talkbox.core.quest;

import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import java.util.OptionalLong;

public interface QuestView {
    QuestState state(TbId quest);

    Optional<String> currentStage(TbId quest);

    int objectiveProgress(TbId quest, String objective);

    boolean objectiveComplete(TbId quest, String objective);

    int timesCompleted(TbId quest);

    default OptionalLong timeLeftMillis(TbId quest) {
        return OptionalLong.empty();
    }

    default long cooldownLeftMillis(TbId quest) {
        return 0;
    }

    default Optional<String> failReason(TbId quest) {
        return Optional.empty();
    }

    default boolean available(TbId quest) {
        return state(quest) == QuestState.NOT_STARTED;
    }
}
