package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.logic.ObjectiveEvent;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

record AddonEvent(Kind kind, Optional<TbId> id, Supplier<Set<TbId>> lazyTags, String detail, int amount) implements ObjectiveEvent {
    @Override
    public Set<TbId> tags() {
        return lazyTags.get();
    }
}
