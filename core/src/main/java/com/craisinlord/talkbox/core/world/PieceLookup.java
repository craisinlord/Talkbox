package com.craisinlord.talkbox.core.world;

import java.util.Collection;
import java.util.List;

@FunctionalInterface
public interface PieceLookup {
    PieceLookup NONE = structures -> List.of();

    List<PieceFrame> around(Collection<String> structures);
}
