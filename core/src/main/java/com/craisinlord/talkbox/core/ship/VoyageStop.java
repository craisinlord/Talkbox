package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.TimeWindow;
import java.util.Objects;

public record VoyageStop(String id, PlaceRef.Point at, TimeWindow window) {
    public VoyageStop {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(window, "window");
    }
}
