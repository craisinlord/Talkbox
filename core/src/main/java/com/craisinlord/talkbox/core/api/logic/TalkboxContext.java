package com.craisinlord.talkbox.core.api.logic;

import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

public interface TalkboxContext {
    UUID player();

    String playerName();

    Optional<TbId> npc();

    Optional<TbId> dialogue();

    long gameTime();

    RandomGenerator random();

    Optional<Value> variable(String name);

    boolean flag(String name);

    QuestState questState(TbId quest);

    int questCompletions(TbId quest);

    int countItems(TbId item);

    Optional<Double> affinity(TbId npc);

    Optional<Double> reputation(TbId faction);

    Optional<TbId> dimension();

    long dayTime();

    long day();
}
