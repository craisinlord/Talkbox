package com.craisinlord.talkbox.core.editor.locate;

import java.util.List;
import java.util.Objects;

public record Located(TextSlot slot, String translateKey, List<Place> places, String problem) {
    public Located {
        Objects.requireNonNull(slot, "slot");
        translateKey = translateKey == null ? "" : translateKey;
        places = List.copyOf(places);
        problem = problem == null ? "" : problem;
    }

    static Located failed(TextSlot slot, String problem) {
        return new Located(slot, "", List.of(), problem);
    }

    public boolean found() {
        return !places.isEmpty();
    }
}
