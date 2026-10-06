package com.craisinlord.talkbox.core.load.format;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class FormatChain {
    public static final String FIELD = "format";
    public static final int FIRST_FORMAT = 1;
    public static final FormatChain NONE = new FormatChain(List.of());

    private final List<FormatUpgrader> steps;

    private FormatChain(List<FormatUpgrader> steps) {
        this.steps = List.copyOf(steps);
    }

    public static FormatChain of(FormatUpgrader... steps) {
        return new FormatChain(List.of(steps));
    }

    public static FormatChain of(List<FormatUpgrader> steps) {
        return new FormatChain(steps);
    }

    public FormatChain then(FormatUpgrader next) {
        List<FormatUpgrader> extended = new ArrayList<>(steps);
        extended.add(Objects.requireNonNull(next, "next"));
        return new FormatChain(extended);
    }

    public int currentFormat() {
        return FIRST_FORMAT + steps.size();
    }

    public int declaredFormat(JsonObject json, ParseContext ctx) throws ContentException {
        JsonElement value = json.get(FIELD);
        if (value == null || value.isJsonNull()) {
            ctx.problems().info(ctx.file(), FIELD, "Missing \"format\"; assuming format " + FIRST_FORMAT + ". Add \"format\": " + currentFormat() + " to silence this");
            return FIRST_FORMAT;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw ctx.at(FIELD).fail("\"format\" must be a whole number");
        }
        double number = value.getAsDouble();
        if (number != Math.rint(number)) {
            throw ctx.at(FIELD).fail("\"format\" must be a whole number");
        }
        return (int) number;
    }

    public JsonObject upgrade(JsonObject json, ParseContext ctx) throws ContentException {
        int format = declaredFormat(json, ctx);
        if (format < FIRST_FORMAT) {
            throw ctx.at(FIELD).fail("Format " + format + " is not valid; formats start at " + FIRST_FORMAT);
        }
        if (format > currentFormat()) {
            throw ctx.at(FIELD).fail("Format " + format + " is newer than this version of Talkbox supports (" + currentFormat() + "); update Talkbox");
        }
        if (format == currentFormat() && json.has(FIELD)) {
            return json;
        }
        JsonObject current = json.deepCopy();
        for (int from = format; from < currentFormat(); from++) {
            JsonObject next;
            try {
                next = steps.get(from - FIRST_FORMAT).upgrade(current);
            } catch (RuntimeException e) {
                throw new ContentException(ctx.describe(), "Upgrading from format " + from + " to " + (from + 1) + " failed: " + e.getMessage(), e);
            }
            if (next == null) {
                throw new ContentException(ctx.describe(), "Upgrading from format " + from + " to " + (from + 1) + " produced nothing");
            }
            current = next;
        }
        current.add(FIELD, new JsonPrimitive(currentFormat()));
        return current;
    }
}
