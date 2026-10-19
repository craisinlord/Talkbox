package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.UUID;

public interface BarkEnvironment {
    long gameTime();

    ActionContext context(UUID player, NpcHandle npc);

    BarkMemory memory(UUID player);

    boolean inConversation(UUID player, NpcHandle npc);

    default void memoryChanged(UUID player) {}

    default boolean canSee(UUID player, NpcHandle npc) {
        return true;
    }

    default boolean canReceive(UUID player) {
        return true;
    }

    default Localized npcName(UUID player, NpcHandle npc) {
        return null;
    }

    default void log(String message, Throwable error) {}

    default void turn(Runnable body) {
        body.run();
    }
}
