package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.trigger.TriggerBusy;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;

public record TriggerLaunch(UUID player, String source, int priority, TriggerBusy busy, long expiresAtTick, BooleanSupplier stillValid,
        Target start, List<Action> actions, TbId npc, TbId speaker, String itemHandle, TriggerKind kind, Runnable onLaunched,
        Runnable onBegin, Runnable onEnd, long calmUntilTick) {
    public enum Outcome { LAUNCHED, QUEUED, SKIPPED, FAILED }

    public TriggerLaunch {
        Objects.requireNonNull(player, "player");
        source = source == null ? "" : source;
        busy = busy == null ? TriggerBusy.QUEUE : busy;
        stillValid = stillValid == null ? () -> true : stillValid;
        actions = actions == null ? List.of() : List.copyOf(actions);
        kind = kind == null ? TriggerKind.EVENT : kind;
    }

    public TriggerLaunch(UUID player, String source, int priority, TriggerBusy busy, long expiresAtTick, BooleanSupplier stillValid,
            Target start, List<Action> actions, TbId npc, TbId speaker, String itemHandle, TriggerKind kind, Runnable onLaunched) {
        this(player, source, priority, busy, expiresAtTick, stillValid, start, actions, npc, speaker, itemHandle, kind, onLaunched, null, null, 0L);
    }

    public boolean actionsOnly() {
        return start == null;
    }
}
