package com.craisinlord.talkbox.core.api.logic;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import java.util.Set;

public interface ObjectiveEvent {
    enum Kind { POLL, INVENTORY_CHANGED, KILL, CRAFT, TALK, NODE_REACHED, MOVED, ADVANCEMENT, BLOCK_USED, HANDED_IN, CUSTOM }

    Kind kind();

    Optional<TbId> id();

    Set<TbId> tags();

    String detail();

    int amount();

    default boolean is(Kind wanted, TbId wantedId) {
        return kind() == wanted && id().isPresent() && id().get().equals(wantedId);
    }
}
