package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.DayTime;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.TimeWindow;
import com.craisinlord.talkbox.core.behavior.load.BehaviorParser;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class VoyageParser {
    private static final String[] FIELDS = {"ship", "stops", "speed", "assist", "altitude", "land"};
    private static final String[] STOP_FIELDS = {"id", "at", "from", "to"};

    private VoyageParser() {}

    public static VoyageSpec parse(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        String ship = fields.requireString("ship").trim();
        if (ship.isEmpty()) {
            throw fields.at("ship").fail("\"ship\" needs a ship name");
        }
        double speed = fields.optDouble("speed", 8);
        if (!(speed > 0) || speed > PilotOrder.MAX_SPEED) {
            throw fields.at("speed").fail("\"speed\" must be greater than 0 and at most " + (int) PilotOrder.MAX_SPEED);
        }
        double assist = fields.optDouble("assist", 1);
        if (!(assist >= 0) || assist > 1) {
            throw fields.at("assist").fail("\"assist\" must be between 0 and 1");
        }
        double altitude = fields.optDouble("altitude", Double.NaN);
        if (fields.has("altitude") && !Double.isFinite(altitude)) {
            throw fields.at("altitude").fail("\"altitude\" must be a height");
        }
        JsonArray array = JsonFields.array(fields.require("stops"), fields.at("stops"));
        if (array.size() < 2) {
            throw fields.at("stops").fail("A voyage needs at least two stops");
        }
        List<VoyageStop> stops = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            VoyageStop stop = stop(array.get(i), i, fields.at("stops").at(i));
            if (!ids.add(stop.id())) {
                throw fields.at("stops").at(i).fail("Stop id '" + stop.id() + "' is used twice");
            }
            stops.add(stop);
        }
        fields.finish();
        VoyageSpec spec = new VoyageSpec(ship, stops, speed, assist, altitude, fields.optBool("land", false));
        if (VoyageClock.coveredTicks(spec) != DayTime.DAY_LENGTH) {
            throw fields.at("stops").fail("Stops must be listed in the order the ship visits them, with times that do not overlap");
        }
        for (int i = 0; i < stops.size(); i++) {
            double needed = VoyageClock.neededSpeed(spec, i);
            if (needed > speed) {
                ctx.warn(String.format(Locale.ROOT, "The leg from '%s' takes %.1f blocks a second but \"speed\" is %.1f; watched ships arrive late",
                        stops.get(i).id(), needed, speed));
            }
        }
        return spec;
    }

    private static VoyageStop stop(JsonElement json, int index, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, STOP_FIELDS);
        String id = Keys.keyOrIndex(fields, "id", index);
        PlaceRef place = PlaceParser.parse(fields.require("at"), fields.at("at"));
        if (!(place instanceof PlaceRef.Point point) || point.onShip()) {
            throw fields.at("at").fail("A stop needs coordinates: [x, y, z] or {\"pos\": [x, y, z], \"dimension\": ...}");
        }
        int from = BehaviorParser.time(fields.require("from"), fields.at("from"));
        int to = BehaviorParser.time(fields.require("to"), fields.at("to"));
        if (from == to) {
            throw ctx.fail("\"from\" and \"to\" must differ");
        }
        fields.finish();
        return new VoyageStop(id, point, new TimeWindow(from, to, null));
    }
}
