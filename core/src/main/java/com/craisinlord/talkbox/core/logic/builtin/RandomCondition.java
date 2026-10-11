package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record RandomCondition(double chance, Per per, int salt) implements Condition {
    public enum Per {
        CHECK,
        DAY,
        SESSION;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Per byName(String name) {
            for (Per per : values()) {
                if (per.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                    return per;
                }
            }
            return null;
        }
    }

    public RandomCondition {
        Objects.requireNonNull(per, "per");
        if (!(chance >= 0 && chance <= 1)) {
            throw new IllegalArgumentException("chance must be within 0..1");
        }
    }

    public static RandomCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        double chance = JsonFields.requireDouble(obj, "chance", ctx);
        if (!(chance >= 0 && chance <= 1)) {
            throw ctx.at("chance").fail("Expected a chance between 0 and 1 but found " + obj.get("chance"));
        }
        String perName = JsonFields.optToken(obj, "per", "check", ctx);
        Per per = Per.byName(perName);
        if (per == null) {
            throw ctx.at("per").fail("Unknown value '" + perName + "'; expected check, day or session");
        }
        String key = JsonFields.optToken(obj, "key", ctx.describe(), ctx);
        return new RandomCondition(chance, per, key.hashCode());
    }

    @Override
    public boolean test(EvalContext ctx) {
        return roll(ctx) < chance;
    }

    public double roll(EvalContext ctx) {
        switch (per) {
            case DAY:
                return dailyRoll(ctx.playerId(), ctx.world().day(), salt);
            case SESSION:
                return sessionRoll(ctx);
            default:
                return ctx.random().nextDouble();
        }
    }

    private double sessionRoll(EvalContext ctx) {
        VariableRef ref = new VariableRef(VariableScope.SESSION, "talkbox.random." + Integer.toHexString(salt));
        Optional<Value> stored = ctx.variables().find(ref);
        if (stored.isPresent()) {
            return stored.get().asNumber();
        }
        double roll = ctx.random().nextDouble();
        ctx.variables().set(ref, Value.of(roll));
        return roll;
    }

    public static double dailyRoll(UUID player, long day, int salt) {
        long h = mix(player.getMostSignificantBits() ^ Long.rotateLeft(player.getLeastSignificantBits(), 32));
        h = mix(h ^ day * 0x9E3779B97F4A7C15L);
        h = mix(h ^ salt);
        return (h >>> 11) * 0x1.0p-53;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
        z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return z ^ (z >>> 33);
    }

    @Override
    public String describe() {
        String percent = Value.of(Math.round(chance * 1000) / 10.0).asString();
        return percent + "% chance" + (per == Per.CHECK ? "" : " per " + per.serializedName());
    }
}
