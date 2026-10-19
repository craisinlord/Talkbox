package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.bark.BarkTrigger;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.UUID;

@FunctionalInterface
public interface BarkListener {
    BarkListener NONE = (player, npc, trigger, selection) -> {};

    void onSelection(UUID player, NpcHandle npc, BarkTrigger trigger, BarkSelection selection);
}
