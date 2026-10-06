package com.craisinlord.talkbox.core.state;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.OptionalLong;

public interface MemoryView {
    int timesTalked(TbId npc);

    boolean hasMet(TbId npc);

    boolean seenNode(TbId dialogue, String node);

    int nodeVisits(TbId dialogue, String node);

    OptionalLong lastSeen(String contentRef);

    boolean choiceTaken(String choiceRef);

    default String choiceRef(String written) {
        return written;
    }
}
