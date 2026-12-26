package com.craisinlord.talkbox.core.trigger;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import java.util.List;
import java.util.Objects;

public record TriggerDefinition(
        String key,
        boolean explicitId,
        TriggerEvent event,
        Condition when,
        boolean once,
        int cooldownTicks,
        int maxPerDay,
        TriggerScope scope,
        int priority,
        TriggerBusy busy,
        int expireTicks,
        int delayTicks,
        Target start,
        TbId npc,
        boolean requireNpc,
        TbId speaker,
        List<Action> actions,
        int consume,
        boolean whenCalm,
        String inside) {
    public static final int UNLIMITED_PER_DAY = 0;

    public TriggerDefinition {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(event, "event");
        when = when == null ? Condition.ALWAYS : when;
        cooldownTicks = Math.max(0, cooldownTicks);
        maxPerDay = Math.max(0, maxPerDay);
        scope = scope == null ? TriggerScope.PLAYER : scope;
        busy = busy == null ? TriggerBusy.QUEUE : busy;
        expireTicks = Math.max(0, expireTicks);
        delayTicks = Math.max(0, delayTicks);
        actions = actions == null ? List.of() : List.copyOf(actions);
        consume = Math.max(0, consume);
    }

    public TriggerEventType type() {
        return event.type();
    }

    public boolean matches(Occurrence occurrence, String ref) {
        if (!event.matches(occurrence)) {
            return false;
        }
        return !(occurrence instanceof Occurrence.RegionEdge edge) || edge.region().equals(ref);
    }

    public int specificity() {
        return event.specificity() + (when == Condition.ALWAYS ? 0 : 1);
    }

    public boolean hasEffect() {
        return start != null || !actions.isEmpty();
    }

    public TriggerKind kind() {
        switch (event.type()) {
            case REGION:
                return TriggerKind.REGION;
            case ITEM_USE:
                return TriggerKind.ITEM_USE;
            case ADVANCEMENT:
                return TriggerKind.ADVANCEMENT;
            case QUEST:
                return TriggerKind.QUEST;
            default:
                return TriggerKind.EVENT;
        }
    }
}
