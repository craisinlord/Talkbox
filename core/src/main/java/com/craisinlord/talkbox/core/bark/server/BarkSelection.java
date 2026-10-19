package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record BarkSelection(Bark winner, BarkTriggerSpec matched, Decision decision, List<Candidate> candidates) {
    public enum Decision { NO_CANDIDATES, ONLY_CANDIDATE, PRIORITY, SPECIFICITY, RECENCY, RANDOM }

    public enum Verdict {
        CHOSEN,
        NO_TRIGGER,
        RATE_LIMITED,
        ONCE_USED,
        COOLDOWN,
        DAILY_LIMIT,
        FAILED_CONDITION,
        NO_LINE,
        LOWER_PRIORITY,
        LOWER_SPECIFICITY,
        SEEN_MORE_RECENTLY,
        LOST_ROLL
    }

    public record Candidate(String key, Verdict verdict, String error) {
        public Candidate {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(verdict, "verdict");
        }
    }

    public BarkSelection {
        Objects.requireNonNull(decision, "decision");
        candidates = List.copyOf(candidates);
    }

    public Optional<Bark> chosen() {
        return Optional.ofNullable(winner);
    }

    public Verdict verdictOf(String key) {
        for (Candidate candidate : candidates) {
            if (candidate.key().equals(key)) {
                return candidate.verdict();
            }
        }
        return Verdict.NO_TRIGGER;
    }
}
