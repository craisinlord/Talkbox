package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;

public final class QuestDuration {
    public static final long TICKS_PER_SECOND = 20L;
    public static final long GAME_DAY_TICKS = 24000L;
    public static final long MILLIS_PER_SECOND = 1000L;
    public static final long REAL_DAY_MILLIS = 86_400_000L;

    private QuestDuration() {}

    public static TimeLimit parseLimit(JsonElement element, ParseContext ctx) throws ContentException {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            JsonFields.warnUnknown(obj, ctx, List.of("duration", "clock"));
            QuestClock clock = parseClock(obj, ctx);
            if (!obj.has("duration")) {
                throw JsonFields.missing("duration", ctx);
            }
            return limit(obj.get("duration"), clock, ctx.at("duration"));
        }
        return limit(element, QuestClock.GAME, ctx);
    }

    public static QuestClock parseClock(JsonObject obj, ParseContext ctx) throws ContentException {
        String name = JsonFields.optString(obj, "clock", null, ctx);
        if (name == null) {
            return QuestClock.GAME;
        }
        return QuestClock.byName(name).orElseThrow(() -> ctx.at("clock").fail("Unknown clock '" + name + "' (game or real)"));
    }

    static TimeLimit limit(JsonElement element, QuestClock clock, ParseContext ctx) throws ContentException {
        long amount = amount(element, clock, ctx);
        if (amount <= 0) {
            throw ctx.fail("A time limit must be greater than zero");
        }
        return new TimeLimit(amount, clock);
    }

    public static long amount(JsonElement element, QuestClock clock, ParseContext ctx) throws ContentException {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            long value = JsonFields.asLong(element, ctx);
            if (value < 0) {
                throw ctx.fail("A duration must not be negative");
            }
            return clock == QuestClock.GAME ? value : value * QuestClock.MILLIS_PER_TICK;
        }
        if (JsonFields.isString(element)) {
            long value = parse(element.getAsString(), clock);
            if (value < 0) {
                throw ctx.fail("Invalid duration '" + element.getAsString() + "' (for example 90s, 10m, 1h30m, 2d or 600t)");
            }
            return value;
        }
        throw ctx.fail("Expected a tick count, a duration like \"10m\" or {\"duration\": ..., \"clock\": ...}");
    }

    public static long parse(String text, QuestClock clock) {
        String value = text.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return -1;
        }
        long total = 0;
        int i = 0;
        while (i < value.length()) {
            int start = i;
            while (i < value.length() && Character.isDigit(value.charAt(i))) {
                i++;
            }
            if (start == i || i >= value.length() || i - start > 9) {
                return -1;
            }
            long number = Long.parseLong(value.substring(start, i));
            long unit = unit(value.charAt(i), clock);
            if (unit < 0) {
                return -1;
            }
            total += number * unit;
            i++;
        }
        return total;
    }

    private static long unit(char suffix, QuestClock clock) {
        boolean game = clock == QuestClock.GAME;
        switch (suffix) {
            case 't':
                return game ? 1 : QuestClock.MILLIS_PER_TICK;
            case 's':
                return game ? TICKS_PER_SECOND : MILLIS_PER_SECOND;
            case 'm':
                return game ? TICKS_PER_SECOND * 60 : MILLIS_PER_SECOND * 60;
            case 'h':
                return game ? TICKS_PER_SECOND * 3600 : MILLIS_PER_SECOND * 3600;
            case 'd':
                return game ? GAME_DAY_TICKS : REAL_DAY_MILLIS;
            default:
                return -1;
        }
    }
}
