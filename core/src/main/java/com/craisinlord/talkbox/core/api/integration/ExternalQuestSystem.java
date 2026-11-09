package com.craisinlord.talkbox.core.api.integration;

import java.util.UUID;

public interface ExternalQuestSystem {
    String id();

    String displayName();

    ExternalQuestState questState(UUID player, String quest);

    default ExternalQuestState taskState(UUID player, String quest, String task) {
        return ExternalQuestState.UNKNOWN;
    }

    default long taskProgress(UUID player, String quest, String task) {
        return 0L;
    }

    boolean perform(UUID player, ExternalQuestOp op);
}
