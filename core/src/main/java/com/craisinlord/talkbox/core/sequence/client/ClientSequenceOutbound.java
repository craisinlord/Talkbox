package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.sequence.net.SequencePayload;

@FunctionalInterface
public interface ClientSequenceOutbound {
    void send(SequencePayload payload);
}
