package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record VoyageSpec(String ship, List<VoyageStop> stops, double speed, double assist, double altitude, boolean land) {
    public VoyageSpec {
        Objects.requireNonNull(ship, "ship");
        stops = List.copyOf(stops);
        if (stops.size() < 2) {
            throw new IllegalArgumentException("A voyage needs at least two stops");
        }
    }

    public boolean hasAltitude() {
        return !Double.isNaN(altitude);
    }

    public PilotOrder order(boolean landing) {
        return new PilotOrder(ship, speed, assist, altitude, landing);
    }

    public TbId dimension() {
        return stops.get(0).at().dimension();
    }

    public Optional<Integer> stopIndex(String id) {
        for (int i = 0; i < stops.size(); i++) {
            if (stops.get(i).id().equals(id)) {
                return Optional.of(i);
            }
        }
        return Optional.empty();
    }
}
