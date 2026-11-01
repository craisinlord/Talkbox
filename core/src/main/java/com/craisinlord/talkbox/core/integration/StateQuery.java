package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.integration.ExternalQuestState;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public record StateQuery(String key, Set<ExternalQuestState> accepted) {
    public static final String STARTED = "started";
    public static final String NOT_STARTED = "not_started";
    public static final String NOT_COMPLETED = "not_completed";
    public static final String KEYS = "unknown, locked, available, active, completed, failed, started, not_started, not_completed";

    public StateQuery {
        accepted = Set.copyOf(accepted);
    }

    public static StateQuery completed() {
        return new StateQuery(ExternalQuestState.COMPLETED.key(), EnumSet.of(ExternalQuestState.COMPLETED));
    }

    public static Optional<StateQuery> parse(String text) {
        if (text == null) {
            return Optional.empty();
        }
        String key = text.trim().toLowerCase(Locale.ROOT);
        switch (key) {
            case STARTED:
                return Optional.of(new StateQuery(key, EnumSet.of(ExternalQuestState.ACTIVE, ExternalQuestState.COMPLETED, ExternalQuestState.FAILED)));
            case NOT_STARTED:
                return Optional.of(new StateQuery(key, EnumSet.of(ExternalQuestState.LOCKED, ExternalQuestState.AVAILABLE)));
            case NOT_COMPLETED:
                return Optional.of(new StateQuery(key, EnumSet.complementOf(EnumSet.of(ExternalQuestState.COMPLETED))));
            default:
                return ExternalQuestState.byKey(key).map(state -> new StateQuery(key, EnumSet.of(state)));
        }
    }

    public boolean test(ExternalQuestState state) {
        return accepted.contains(state == null ? ExternalQuestState.UNKNOWN : state);
    }
}
