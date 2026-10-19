package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkLine;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.BarkTrigger;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import com.craisinlord.talkbox.core.bark.server.BarkSelection.Candidate;
import com.craisinlord.talkbox.core.bark.server.BarkSelection.Decision;
import com.craisinlord.talkbox.core.bark.server.BarkSelection.Verdict;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;
import java.util.random.RandomGenerator;

public final class BarkSelector {
    private BarkSelector() {}

    public record Request(BarkSet set, BarkTrigger trigger, double distance, EvalContext ctx, BarkMemory memory,
            long gameTime, long day, boolean rateLimited) {
        public Request {
            Objects.requireNonNull(set, "set");
            Objects.requireNonNull(trigger, "trigger");
            Objects.requireNonNull(ctx, "ctx");
            Objects.requireNonNull(memory, "memory");
        }
    }

    public static BarkSelection select(Request request) {
        List<Scored> all = new ArrayList<>();
        List<Scored> pool = new ArrayList<>();
        for (Bark bark : request.set().barks()) {
            Scored scored = score(bark, request);
            all.add(scored);
            if (scored.verdict == null) {
                pool.add(scored);
            }
        }
        Decision decision;
        if (pool.isEmpty()) {
            decision = Decision.NO_CANDIDATES;
        } else if (pool.size() == 1) {
            decision = Decision.ONLY_CANDIDATE;
        } else {
            decision = null;
            pool = narrow(pool, s -> s.bark.priority(), Verdict.LOWER_PRIORITY);
            if (pool.size() == 1) {
                decision = Decision.PRIORITY;
            }
            if (decision == null) {
                pool = narrow(pool, s -> s.specificity, Verdict.LOWER_SPECIFICITY);
                if (pool.size() == 1) {
                    decision = Decision.SPECIFICITY;
                }
            }
            if (decision == null) {
                pool = narrow(pool, BarkSelector::staleness, Verdict.SEEN_MORE_RECENTLY);
                if (pool.size() == 1) {
                    decision = Decision.RECENCY;
                }
            }
            if (decision == null) {
                Scored pick = pick(pool, s -> s.bark.weight(), request.ctx().random());
                for (Scored loser : pool) {
                    if (loser != pick) {
                        loser.verdict = Verdict.LOST_ROLL;
                    }
                }
                pool = List.of(pick);
                decision = Decision.RANDOM;
            }
        }
        Scored winner = pool.isEmpty() ? null : pool.get(0);
        if (winner != null) {
            winner.verdict = Verdict.CHOSEN;
        }
        List<Candidate> candidates = new ArrayList<>(all.size());
        for (Scored s : all) {
            candidates.add(new Candidate(s.bark.key(), s.verdict, s.error));
        }
        return new BarkSelection(winner == null ? null : winner.bark, winner == null ? null : winner.spec, decision, candidates);
    }

    public static BarkLine pickLine(Bark bark, EvalContext ctx, String avoidKey) {
        List<BarkLine> eligible = eligibleLines(bark, ctx);
        if (eligible.isEmpty()) {
            return null;
        }
        if (eligible.size() > 1 && avoidKey != null) {
            List<BarkLine> fresh = new ArrayList<>(eligible.size());
            for (BarkLine line : eligible) {
                if (!line.key().equals(avoidKey)) {
                    fresh.add(line);
                }
            }
            if (!fresh.isEmpty()) {
                eligible = fresh;
            }
        }
        return pick(eligible, BarkLine::weight, ctx.random());
    }

    static List<BarkLine> eligibleLines(Bark bark, EvalContext ctx) {
        List<BarkLine> eligible = new ArrayList<>(bark.lines().size());
        for (BarkLine line : bark.lines()) {
            if (passes(line.condition(), ctx)) {
                eligible.add(line);
            }
        }
        return eligible;
    }

    static <T> T pick(List<T> items, ToIntFunction<T> weight, RandomGenerator random) {
        long total = 0;
        for (T item : items) {
            total += Math.max(0, weight.applyAsInt(item));
        }
        if (total <= 0) {
            return items.get(random.nextInt(items.size()));
        }
        long cursor = random.nextLong(total);
        for (T item : items) {
            cursor -= Math.max(0, weight.applyAsInt(item));
            if (cursor < 0) {
                return item;
            }
        }
        return items.get(items.size() - 1);
    }

    private static Scored score(Bark bark, Request request) {
        Scored scored = new Scored(bark);
        BarkTriggerSpec spec = null;
        for (BarkTriggerSpec candidate : bark.triggers()) {
            if (candidate.matches(request.trigger(), request.distance())
                    && (spec == null || candidate.specificity() > spec.specificity())) {
                spec = candidate;
            }
        }
        if (spec == null) {
            scored.verdict = Verdict.NO_TRIGGER;
            return scored;
        }
        scored.spec = spec;
        scored.specificity = bark.conditionSpecificity() + spec.specificity();
        String ref = request.set().ref(bark);
        BarkMemory memory = request.memory();
        scored.lastSeen = memory.lastTime(ref);
        if (request.rateLimited() && !bark.interrupt()) {
            scored.verdict = Verdict.RATE_LIMITED;
        } else if (bark.once() && memory.count(ref) > 0) {
            scored.verdict = Verdict.ONCE_USED;
        } else if (bark.cooldownTicks() > 0 && scored.lastSeen.isPresent()
                && request.gameTime() - scored.lastSeen.getAsLong() < bark.cooldownTicks()) {
            scored.verdict = Verdict.COOLDOWN;
        } else if (bark.maxPerDay() > 0 && memory.countOn(ref, request.day()) >= bark.maxPerDay()) {
            scored.verdict = Verdict.DAILY_LIMIT;
        } else {
            try {
                if (bark.condition() != Condition.ALWAYS && !bark.condition().test(request.ctx())) {
                    scored.verdict = Verdict.FAILED_CONDITION;
                } else if (eligibleLines(bark, request.ctx()).isEmpty()) {
                    scored.verdict = Verdict.NO_LINE;
                }
            } catch (RuntimeException e) {
                scored.verdict = Verdict.FAILED_CONDITION;
                scored.error = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            }
        }
        return scored;
    }

    private static boolean passes(Condition condition, EvalContext ctx) {
        if (condition == null || condition == Condition.ALWAYS) {
            return true;
        }
        try {
            return condition.test(ctx);
        } catch (RuntimeException e) {
            return false;
        }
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
        private final Bark bark;
        private BarkTriggerSpec spec;
        private int specificity;
        private OptionalLong lastSeen = OptionalLong.empty();
        private Verdict verdict;
        private String error;

        private Scored(Bark bark) {
            this.bark = bark;
        }
    }
}
