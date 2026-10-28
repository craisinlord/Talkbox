package com.craisinlord.talkbox.core.quest.engine;

@FunctionalInterface
public interface QuestListener {
    QuestListener NONE = (change, snapshot) -> {};

    void onChange(QuestChange change, QuestDelta snapshot);

    default void turn(Runnable body) {
        body.run();
    }
}
