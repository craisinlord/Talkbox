package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import java.util.UUID;

public interface ReputationChangedEvent {
    UUID player();

    TbId faction();

    double before();

    double now();

    Optional<String> tierBefore();

    Optional<String> tierNow();
}
