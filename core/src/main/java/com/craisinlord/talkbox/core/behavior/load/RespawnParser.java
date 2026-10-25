package com.craisinlord.talkbox.core.behavior.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.RespawnRule;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Condition;
import com.google.gson.JsonElement;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RespawnParser {
    public static final String KEY = "respawn";
    public static final String DAWN = "dawn";
    public static final String DEATH = "death";
    private static final Pattern DURATION = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*([smhd])");
    private static final double MAX_SECONDS = 100_000_000;

    private RespawnParser() {}

    public static RespawnRule parse(JsonElement json, LogicReader logic, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
            return json.getAsBoolean() ? RespawnRule.DEFAULT : null;
        }
        ContentFields fields = ContentFields.of(json, ctx, "delay", "at", "if", "max", "drop_equipment");
        boolean dawn = fields.has("delay") && JsonFields.isString(fields.get("delay"))
                && DAWN.equals(fields.get("delay").getAsString().trim().toLowerCase(Locale.ROOT));
        int delay = !fields.has("delay") || dawn ? RespawnRule.DEFAULT_DELAY_TICKS : ticks(fields.get("delay"), fields.at("delay"));
        PlaceRef at = fields.has("at") ? place(fields.get("at"), fields.at("at")) : PlaceRef.HOME;
        Condition when = fields.has("if") ? fields.condition("if", logic) : Condition.ALWAYS;
        int max = 0;
        if (fields.has("max")) {
            max = fields.optInt("max", 0);
            if (max < 1) {
                throw fields.at("max").fail("Must be at least 1; leave it out for no limit");
            }
        }
        RespawnRule rule = new RespawnRule(delay, dawn, at, when, max, fields.optBool("drop_equipment", false));
        fields.finish();
        return rule;
    }

    private static PlaceRef place(JsonElement json, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(json) && DEATH.equals(json.getAsString().trim())) {
            return PlaceRef.HERE;
        }
        return PlaceParser.parseStored(json, ctx);
    }

    static int ticks(JsonElement json, ParseContext ctx) throws ContentException {
        double seconds;
        if (JsonFields.isString(json)) {
            Matcher matcher = DURATION.matcher(json.getAsString().trim().toLowerCase(Locale.ROOT));
            if (!matcher.matches()) {
                throw ctx.fail("Expected \"dawn\", a number of seconds or a time like \"30s\", \"5m\", \"2h\" or \"1d\" but found '"
                        + json.getAsString() + "'");
            }
            seconds = Double.parseDouble(matcher.group(1)) * unit(matcher.group(2));
        } else {
            seconds = JsonFields.asNumber(json, ctx);
        }
        if (!(seconds >= 1) || seconds > MAX_SECONDS) {
            throw ctx.fail("Must be at least 1 second and at most " + (long) MAX_SECONDS + " seconds");
        }
        return (int) Math.round(seconds * BehaviorParser.TICKS_PER_SECOND);
    }

    private static int unit(String name) {
        switch (name) {
            case "m":
                return 60;
            case "h":
                return 3_600;
            case "d":
                return 86_400;
            default:
                return 1;
        }
    }
}
