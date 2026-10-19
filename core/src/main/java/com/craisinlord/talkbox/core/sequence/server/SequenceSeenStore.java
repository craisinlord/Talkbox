package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public interface SequenceSeenStore {
    SequenceSeenStore NONE = new SequenceSeenStore() {
        @Override
        public boolean hasSeen(UUID player, TbId sequence) {
            return false;
        }

        @Override
        public void markSeen(UUID player, TbId sequence) {}
    };

    boolean hasSeen(UUID player, TbId sequence);

    void markSeen(UUID player, TbId sequence);

    static SequenceSeenStore inMemory() {
        Set<String> seen = new HashSet<>();
        return new SequenceSeenStore() {
            @Override
            public synchronized boolean hasSeen(UUID player, TbId sequence) {
                return seen.contains(player + "|" + sequence);
            }

            @Override
            public synchronized void markSeen(UUID player, TbId sequence) {
                seen.add(player + "|" + sequence);
            }
        };
    }
}
