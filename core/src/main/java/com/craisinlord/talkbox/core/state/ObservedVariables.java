package com.craisinlord.talkbox.core.state;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class ObservedVariables implements Variables {
    private final Variables delegate;
    private final UUID player;
    private final TbId npc;
    private final VariableSink sink;

    public ObservedVariables(Variables delegate, UUID player, TbId npc, VariableSink sink) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.player = player;
        this.npc = npc;
        this.sink = sink == null ? VariableSink.NONE : sink;
    }

    public static Variables wrap(Variables delegate, UUID player, TbId npc, VariableSink sink) {
        return sink == null || sink == VariableSink.NONE ? delegate : new ObservedVariables(delegate, player, npc, sink);
    }

    public Variables delegate() {
        return delegate;
    }

    @Override
    public Variables unobserved() {
        return delegate.unobserved();
    }

    @Override
    public Optional<Value> find(VariableRef ref) {
        return delegate.find(ref);
    }

    @Override
    public void set(VariableRef ref, Value value) {
        if (!observed(ref)) {
            delegate.set(ref, value);
            return;
        }
        Value old = delegate.find(ref).orElse(null);
        delegate.set(ref, value);
        Value now = delegate.find(ref).orElse(null);
        notify(ref, old, now);
    }

    @Override
    public void remove(VariableRef ref) {
        if (!observed(ref)) {
            delegate.remove(ref);
            return;
        }
        Value old = delegate.find(ref).orElse(null);
        delegate.remove(ref);
        Value now = delegate.find(ref).orElse(null);
        notify(ref, old, now);
    }

    private static boolean observed(VariableRef ref) {
        return ref.scope() != VariableScope.SESSION;
    }

    private void notify(VariableRef ref, Value old, Value now) {
        if (!Objects.equals(old, now)) {
            sink.changed(player, npc, ref, old, now);
        }
    }
}
