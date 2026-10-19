package com.craisinlord.talkbox.core.bark;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record Bark(
        String key,
        List<BarkTriggerSpec> triggers,
        Condition condition,
        int priority,
        int weight,
        List<BarkLine> lines,
        int cooldownTicks,
        boolean once,
        int maxPerDay,
        BarkAudience audience,
        int durationTicks,
        List<Action> actions,
        boolean interrupt,
        int styleFlags,
        TbId speaker) {
    public static final int AUTO_DURATION = 0;
    public static final int UNLIMITED_PER_DAY = 0;

    public Bark {
        Objects.requireNonNull(key, "key");
        triggers = triggers == null ? List.of() : List.copyOf(triggers);
        condition = condition == null ? Condition.ALWAYS : condition;
        weight = Math.max(0, weight);
        lines = lines == null ? List.of() : List.copyOf(lines);
        cooldownTicks = Math.max(0, cooldownTicks);
        maxPerDay = Math.max(0, maxPerDay);
        audience = audience == null ? BarkAudience.PLAYER : audience;
        durationTicks = Math.max(AUTO_DURATION, durationTicks);
        actions = actions == null ? List.of() : List.copyOf(actions);
    }

    public int conditionSpecificity() {
        return condition == Condition.ALWAYS ? 0 : condition.specificity();
    }

    public Optional<BarkTriggerSpec> match(BarkTrigger trigger) {
        BarkTriggerSpec best = null;
        for (BarkTriggerSpec spec : triggers) {
            if (spec.matches(trigger) && (best == null || spec.specificity() > best.specificity())) {
                best = spec;
            }
        }
        return Optional.ofNullable(best);
    }

    public boolean listensTo(BarkTriggerType type) {
        for (BarkTriggerSpec spec : triggers) {
            if (spec.type() == type) {
                return true;
            }
        }
        return false;
    }

    public boolean hasStyle(int flag) {
        return (styleFlags & flag) != 0;
    }
}
