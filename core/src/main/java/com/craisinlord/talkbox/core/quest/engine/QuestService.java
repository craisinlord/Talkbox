package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.quest.QuestControl;
import com.craisinlord.talkbox.core.quest.QuestView;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface QuestService extends QuestView, QuestControl {
    Availability availability(TbId quest);

    boolean chooseReward(TbId quest, String group, String option);

    boolean turnIn(TbId quest, Map<String, String> choices);

    boolean post(QuestEvent event);

    boolean track(TbId quest);

    boolean untrack(TbId quest);

    List<TbId> tracked();

    List<JournalEntry> journal();

    Optional<JournalEntry> journalEntry(TbId quest);

    QuestDelta snapshot(TbId quest);
}
