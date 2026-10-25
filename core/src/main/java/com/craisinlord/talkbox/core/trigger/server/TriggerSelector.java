package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.trigger.TriggerDefinition;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

public final class TriggerSelector {
    public enum Verdict {
        READY,
        ONCE_USED,
        COOLDOWN,
        DAILY_LIMIT,
        NO_NPC,
        FAILED_CONDITION,
        ERROR;

        public String describe() {
            return name().toLowerCase(Locale.ROOT).replace('_', ' ');
        }
    }

    private TriggerSelector() {}

    public static Verdict limits(TriggerDefinition trigger, String ref, TriggerMemory memory, long gameTime, long day) {
        if (trigger.once() && memory.count(ref) > 0) {
            return Verdict.ONCE_USED;
        }
        if (trigger.cooldownTicks() > 0) {
            OptionalLong last = memory.lastTime(ref);
            if (last.isPresent() && gameTime - last.getAsLong() < trigger.cooldownTicks()) {
                return Verdict.COOLDOWN;
            }
        }
        if (trigger.maxPerDay() > 0 && memory.countOn(ref, day) >= trigger.maxPerDay()) {
            return Verdict.DAILY_LIMIT;
        }
        return Verdict.READY;
    }

    public static Verdict check(TriggerDefinition trigger, String ref, TriggerMemory memory, long gameTime, long day,
            Supplier<? extends EvalContext> ctx, BooleanSupplier npcNearby) {
        Verdict limit = limits(trigger, ref, memory, gameTime, day);
        if (limit != Verdict.READY) {
            return limit;
        }
        try {
            if (trigger.requireNpc() && trigger.npc() != null && !npcNearby.getAsBoolean()) {
                return Verdict.NO_NPC;
            }
            if (trigger.when() != Condition.ALWAYS && !trigger.when().test(ctx.get())) {
                return Verdict.FAILED_CONDITION;
            }
        } catch (RuntimeException e) {
            return Verdict.ERROR;
        }
        return Verdict.READY;
    }

    public static <T> List<T> order(List<T> candidates, Function<T, TriggerDefinition> definition) {
        List<T> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.<T>comparingInt(c -> -definition.apply(c).priority())
                .thenComparingInt(c -> -definition.apply(c).specificity()));
        return sorted;
    }
}
