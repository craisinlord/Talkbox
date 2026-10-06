package com.craisinlord.talkbox.core.state;

import com.craisinlord.talkbox.core.api.TbId;

public interface MemoryWriter extends MemoryView {
    void recordTalk(TbId npc, long gameTime);

    void recordNodeVisit(TbId dialogue, String node, long gameTime);

    void recordSeen(String contentRef, long gameTime);

    void recordChoice(String choiceRef, long gameTime);

    int counter(String key);

    void setCounter(String key, int value);
}
