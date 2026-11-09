package com.craisinlord.talkbox.core.api.sequence;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.logic.TalkboxActionContext;
import java.util.Optional;
import java.util.UUID;

public interface SequenceStepContext extends TalkboxActionContext {
    UUID run();

    TbId sequence();

    double elapsedSeconds();

    Optional<TbId> participant(String field);

    Optional<UUID> participantEntity(String field);

    Optional<StepPosition> position(String field);
}
