package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.debug.SelectionTrace;
import com.craisinlord.talkbox.core.debug.SelectionTrace.Decision;
import com.craisinlord.talkbox.core.debug.SelectionTrace.Verdict;
import com.craisinlord.talkbox.core.logic.EvalContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.ToLongFunction;

public final class EntrySelector {
    public static final String ENTRY_NODE = "@entry";

    private EntrySelector() {}

    public static String entryRef(DialogueDefinition dialogue, Entry entry) {
        return dialogue.contentRef(ENTRY_NODE, entry.key());
    }

    public static EntrySelection select(DialogueDefinition dialogue, EvalContext ctx) {
        return select(dialogue.id(), dialogue.entries(), entry -> entryRef(dialogue, entry), ctx);
    }

    public static Optional<Entry> choose(DialogueDefinition dialogue, EvalContext ctx) {
        List<Scored> pool = new ArrayList<>();
        for (Entry entry : dialogue.entries()) {
            Guard.Outcome outcome = Guard.test(entry.condition(), ctx);
            if (outcome.passed()) {
                pool.add(new Scored(entry, outcome, ctx.memory().lastSeen(entryRef(dialogue, entry))));
            }
        }
        if (pool.size() > 1) {
            pool = narrow(pool, s -> s.entry.priority(), Verdict.LOWER_PRIORITY);
        }
        if (pool.size() > 1) {
            pool = narrow(pool, s -> s.entry.specificity(), Verdict.LOWER_SPECIFICITY);
        }
        if (pool.size() > 1) {
            pool = narrow(pool, EntrySelector::staleness, Verdict.SEEN_MORE_RECENTLY);
        }
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        Scored winner = pool.size() == 1 ? pool.get(0) : Weighted.pick(pool, s -> s.entry.weight(), ctx.random()).item();
        return Optional.of(winner.entry);
    }

    public static EntrySelection select(TbId dialogue, List<Entry> candidates, Function<Entry, String> refs, EvalContext ctx) {
        Objects.requireNonNull(candidates, "candidates");
        Objects.requireNonNull(refs, "refs");
        Objects.requireNonNull(ctx, "ctx");
        List<Scored> scored = new ArrayList<>(candidates.size());
        List<Scored> pool = new ArrayList<>();
        for (Entry entry : candidates) {
            Guard.Outcome outcome = Guard.test(entry.condition(), ctx);
            Scored candidate = new Scored(entry, outcome, ctx.memory().lastSeen(refs.apply(entry)));
            scored.add(candidate);
            if (outcome.passed()) {
                pool.add(candidate);
            }
        }
        Decision decision;
        long roll = 0;
        if (pool.isEmpty()) {
            decision = Decision.NO_CANDIDATES;
        } else if (pool.size() == 1) {
            decision = Decision.ONLY_CANDIDATE;
        } else {
            decision = null;
            pool = narrow(pool, s -> s.entry.priority(), Verdict.LOWER_PRIORITY);
            if (pool.size() == 1) {
                decision = Decision.PRIORITY;
            }
            if (decision == null) {
                pool = narrow(pool, s -> s.entry.specificity(), Verdict.LOWER_SPECIFICITY);
                if (pool.size() == 1) {
                    decision = Decision.SPECIFICITY;
                }
            }
            if (decision == null) {
                pool = narrow(pool, EntrySelector::staleness, Verdict.SEEN_MORE_RECENTLY);
                if (pool.size() == 1) {
                    decision = Decision.RECENCY;
                }
            }
            if (decision == null) {
                Weighted.Pick<Scored> pick = Weighted.pick(pool, s -> s.entry.weight(), ctx.random());
                roll = pick.roll();
                for (Scored loser : pool) {
                    if (loser != pick.item()) {
                        loser.verdict = Verdict.LOST_ROLL;
                    }
                }
                pool = List.of(pick.item());
                decision = Decision.RANDOM;
            }
        }
        Entry winner = null;
        if (!pool.isEmpty()) {
            Scored chosen = pool.get(0);
            chosen.verdict = Verdict.CHOSEN;
            winner = chosen.entry;
        }
        List<SelectionTrace.Candidate> traces = new ArrayList<>(scored.size());
        for (Scored s : scored) {
            traces.add(s.toTrace());
        }
        return new EntrySelection(winner, new SelectionTrace(dialogue, traces, decision, roll));
    }

    private static long staleness(Scored scored) {
        if (scored.lastSeen.isEmpty()) {
            return Long.MAX_VALUE;
        }
        return -Math.max(scored.lastSeen.getAsLong(), Long.MIN_VALUE + 1);
    }

    private static List<Scored> narrow(List<Scored> pool, ToLongFunction<Scored> score, Verdict loserVerdict) {
        long best = Long.MIN_VALUE;
        for (Scored s : pool) {
            best = Math.max(best, score.applyAsLong(s));
        }
        List<Scored> kept = new ArrayList<>();
        for (Scored s : pool) {
            if (score.applyAsLong(s) == best) {
                kept.add(s);
            } else {
                s.verdict = loserVerdict;
            }
        }
        return kept;
    }

    private static final class Scored {
        private final Entry entry;
        private final Guard.Outcome outcome;
        private final OptionalLong lastSeen;
        private Verdict verdict;

        private Scored(Entry entry, Guard.Outcome outcome, OptionalLong lastSeen) {
            this.entry = entry;
            this.outcome = outcome;
            this.lastSeen = lastSeen == null ? OptionalLong.empty() : lastSeen;
            this.verdict = outcome.passed() ? Verdict.LOST_ROLL : Verdict.FAILED_CONDITION;
        }

        private SelectionTrace.Candidate toTrace() {
            return new SelectionTrace.Candidate(
                    entry.key(),
                    entry.fallback() ? "fallback" : Guard.describe(entry.condition()),
                    entry.fallback(),
                    outcome.passed(),
                    outcome.error(),
                    entry.priority(),
                    entry.specificity(),
                    lastSeen,
                    entry.weight(),
                    verdict);
        }
    }
}
