package com.craisinlord.talkbox.core.debug;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

public record SelectionTrace(TbId dialogue, List<Candidate> candidates, Decision decision, long roll) {
    public enum Decision { NO_CANDIDATES, ONLY_CANDIDATE, PRIORITY, SPECIFICITY, RECENCY, RANDOM }

    public enum Verdict { CHOSEN, FAILED_CONDITION, LOWER_PRIORITY, LOWER_SPECIFICITY, SEEN_MORE_RECENTLY, LOST_ROLL }

    public record Candidate(
            String key,
            String condition,
            boolean fallback,
            boolean passed,
            String error,
            int priority,
            int specificity,
            OptionalLong lastSeen,
            int weight,
            Verdict verdict) {
        public Candidate {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(verdict, "verdict");
            lastSeen = lastSeen == null ? OptionalLong.empty() : lastSeen;
        }
    }

    public SelectionTrace {
        Objects.requireNonNull(decision, "decision");
        candidates = List.copyOf(candidates);
    }

    public Optional<Candidate> winner() {
        return candidates.stream().filter(c -> c.verdict() == Verdict.CHOSEN).findFirst();
    }
}
