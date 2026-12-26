package com.craisinlord.talkbox.core.combat.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonElement;
import java.util.Locale;

public final class Durations {
    public static final int TICKS_PER_SECOND = 20;
    private static final int SECONDS_PER_MINUTE = 60;

    private Durations() {}

    public static int ticks(JsonElement json, ParseContext ctx) throws ContentException {
        if (json == null || json.isJsonNull()) {
            return 0;
        }
        if (!json.isJsonPrimitive()) {
            throw ctx.fail("Expected seconds or a duration such as \"20s\", \"2m\" or \"40t\"");
        }
        if (json.getAsJsonPrimitive().isNumber()) {
            return fromSeconds(json.getAsDouble(), ctx);
        }
        String text = json.getAsString().trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            throw ctx.fail("Empty duration");
        }
        char unit = text.charAt(text.length() - 1);
        String number = Character.isLetter(unit) ? text.substring(0, text.length() - 1).trim() : text;
        double value;
        try {
            value = Double.parseDouble(number);
        } catch (NumberFormatException e) {
            throw ctx.fail("Invalid duration \"" + text + "\"; expected seconds or a duration such as \"20s\", \"2m\" or \"40t\"");
        }
        switch (Character.isLetter(unit) ? unit : 's') {
            case 't':
                if (value < 0 || !Double.isFinite(value)) {
                    throw ctx.fail("A duration must be 0 or more");
                }
                return clamp(value);
            case 's':
                return fromSeconds(value, ctx);
            case 'm':
                return fromSeconds(value * SECONDS_PER_MINUTE, ctx);
            default:
                throw ctx.fail("Unknown duration unit '" + unit + "' in \"" + text + "\"; use t, s or m");
        }
    }

    private static int fromSeconds(double seconds, ParseContext ctx) throws ContentException {
        if (seconds < 0 || !Double.isFinite(seconds)) {
            throw ctx.fail("A duration must be 0 or more");
        }
        return clamp(seconds * TICKS_PER_SECOND);
    }

    private static int clamp(double ticks) {
        return (int) Math.min(Integer.MAX_VALUE, Math.round(ticks));
    }
}
