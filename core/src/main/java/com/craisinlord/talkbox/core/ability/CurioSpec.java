package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.world.ItemStackSpec;
import java.util.Objects;

public record CurioSpec(String slot, ItemStackSpec item) {
    public CurioSpec {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(item, "item");
    }
}
