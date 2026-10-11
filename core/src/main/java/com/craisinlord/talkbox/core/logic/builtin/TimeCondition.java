package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;

public record TimeCondition(int from, int to, String period) implements Condition {
    public enum Period {
        DAWN(23000, 0),
        DAY(0, 12000),
        DUSK(12000, 13000),
        NIGHT(13000, 23000);

        private final int from;
        private final int to;

        Period(int from, int to) {
            this.from = from;
            this.to = to;
        }

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Period byName(String name) {
            for (Period period : values()) {
                if (period.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                    return period;
                }
            }
            return null;
        }
    }

    private static final int DAY_LENGTH = (int) ContextRefs.TICKS_PER_DAY;

    public TimeCondition {
        if (from < 0 || from >= DAY_LENGTH || to < 0 || to >= DAY_LENGTH) {
            throw new IllegalArgumentException("time bounds must be within 0..23999");
        }
        if (from == to) {
            throw new IllegalArgumentException("time range is empty");
        }
    }

    public static TimeCondition of(Period period) {
        return new TimeCondition(period.from, period.to, period.serializedName());
    }

    public static TimeCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        if (JsonFields.has(obj, "period")) {
            String name = JsonFields.requireToken(obj, "period", ctx);
            Period period = Period.byName(name);
            if (period == null) {
                throw ctx.at("period").fail("Unknown period '" + name + "'; expected day, night, dawn or dusk");
            }
            return of(period);
        }
        int from = bound(obj, "from", ctx);
        int to = bound(obj, "to", ctx);
        if (from == to) {
            throw ctx.fail("\"from\" and \"to\" must differ");
        }
        return new TimeCondition(from, to, null);
    }

    private static int bound(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        int value = JsonFields.requireInt(obj, key, 0, ctx);
        if (value > DAY_LENGTH) {
            throw ctx.at(key).fail("Expected a day time between 0 and " + DAY_LENGTH + " but found " + value);
        }
        return value % DAY_LENGTH;
    }

    public boolean contains(int timeOfDay) {
        return from < to ? timeOfDay >= from && timeOfDay < to : timeOfDay >= from || timeOfDay < to;
    }

    @Override
    public boolean test(EvalContext ctx) {
        return contains(ContextRefs.timeOfDay(ctx));
    }

    @Override
    public String describe() {
        return period != null ? "During the " + period : "Time of day " + from + "-" + to;
    }
}
