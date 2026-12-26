package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;

@FunctionalInterface
public interface QuestListener {
    QuestListener NONE = (change, snapshot) -> {};

    void onChange(QuestChange change, QuestDelta snapshot);

    default void turn(Runnable body) {
        body.run();
    }

    default void within(TbId quest, Runnable body) {
        body.run();
    }
}
