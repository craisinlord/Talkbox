package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.load.ContentSet;
import java.util.UUID;

interface ServerService {
    String serviceName();

    default void playerLeft(UUID player) {}

    default void contentReloaded(ContentSet content) {}

    default void npcChanged(NpcChange change) {}

    default void stop() {}
}
