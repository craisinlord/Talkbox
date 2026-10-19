package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.sequence.net.SequencePayload;
import java.util.UUID;

@FunctionalInterface
public interface SequenceOutput {
    void send(UUID player, SequencePayload payload);
}
