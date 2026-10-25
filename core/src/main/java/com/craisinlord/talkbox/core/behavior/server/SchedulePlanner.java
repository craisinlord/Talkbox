package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ScheduleBlock;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Objects;
import java.util.function.Predicate;

public final class SchedulePlanner {
    public record Plan(String blockId, PlaceRef at, Activity activity) {
        public Plan {
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(activity, "activity");
        }

        public boolean isDefault() {
            return blockId == null;
        }
    }

    private SchedulePlanner() {}

    public static Plan plan(BehaviorPlan behavior, int timeOfDay, long day, Predicate<Condition> test) {
        ScheduleBlock best = null;
        for (ScheduleBlock block : behavior.schedule()) {
            if (best != null && block.priority() <= best.priority()) {
                continue;
            }
            if (!block.window().contains(timeOfDay) || !block.activeOn(day)) {
                continue;
            }
            if (!block.unconditional() && !safeTest(test, block.when())) {
                continue;
            }
            best = block;
        }
        if (best == null) {
            return new Plan(null, behavior.idleAt(), behavior.idle());
        }
        return new Plan(best.id(), best.at(), best.activity());
    }

    private static boolean safeTest(Predicate<Condition> test, Condition condition) {
        try {
            return test != null && test.test(condition);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
