package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.json.JsonFields;

public record PilotOrder(String ship, double speed, double assist, double altitude, boolean land) {
    public static final double MAX_SPEED = 40;

    public PilotOrder {
        if (!(speed > 0) || speed > MAX_SPEED) {
            throw new IllegalArgumentException("speed");
        }
        if (!(assist >= 0) || assist > 1) {
            throw new IllegalArgumentException("assist");
        }
        if (ship != null && ship.isBlank()) {
            ship = null;
        }
    }

    public static PilotOrder parse(JsonFields f, String ship) throws ContentException {
        double speed = f.optDouble("speed", 8);
        if (!(speed > 0) || speed > MAX_SPEED) {
            throw f.at("speed").fail("\"speed\" must be greater than 0 and at most " + (int) MAX_SPEED);
        }
        double assist = f.optDouble("assist", 1);
        if (!(assist >= 0) || assist > 1) {
            throw f.at("assist").fail("\"assist\" must be between 0 and 1");
        }
        double altitude = f.optDouble("altitude", Double.NaN);
        if (f.has("altitude") && !Double.isFinite(altitude)) {
            throw f.at("altitude").fail("\"altitude\" must be a height");
        }
        return new PilotOrder(ship, speed, assist, altitude, f.optBool("land", false));
    }

    public PilotOrder onShip(String name) {
        return new PilotOrder(name, speed, assist, altitude, land);
    }

    public boolean hasAltitude() {
        return !Double.isNaN(altitude);
    }
}
