package com.craisinlord.talkbox.core.trigger;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.parse.Keys;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record TriggerSet(TbId id, int format, List<TriggerDefinition> triggers) {
    public static final int CURRENT_FORMAT = 1;
    public static final String REF_SEPARATOR = "#";

    public TriggerSet {
        Objects.requireNonNull(id, "id");
        triggers = triggers == null ? List.of() : List.copyOf(triggers);
    }

    public String ref(TriggerDefinition trigger) {
        return ref(trigger.key());
    }

    public String ref(String key) {
        return id + REF_SEPARATOR + key;
    }

    public Optional<TriggerDefinition> trigger(String key) {
        for (TriggerDefinition trigger : triggers) {
            if (trigger.key().equals(key)) {
                return Optional.of(trigger);
            }
        }
        return Keys.position(key, triggers.size()).stream().mapToObj(triggers::get).findFirst();
    }
}
