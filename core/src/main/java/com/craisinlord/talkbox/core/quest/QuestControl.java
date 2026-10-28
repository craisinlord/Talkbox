package com.craisinlord.talkbox.core.quest;

import com.craisinlord.talkbox.core.api.TbId;

public interface QuestControl {
    boolean start(TbId quest);

    boolean advanceStage(TbId quest);

    boolean setStage(TbId quest, String stage);

    boolean addProgress(TbId quest, String objective, int amount);

    boolean complete(TbId quest);

    boolean turnIn(TbId quest);

    default boolean turnIn(TbId quest, java.util.Map<String, String> rewardChoices) {
        return rewardChoices.isEmpty() && turnIn(quest);
    }

    default boolean chooseReward(TbId quest, String group, String option) {
        return false;
    }

    boolean fail(TbId quest);

    boolean reset(TbId quest);

    default boolean abandon(TbId quest) {
        return false;
    }
}
