package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.world.WorldView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Objects;

public record WeatherCondition(Weather weather) implements Condition {
    public enum Weather {
        CLEAR,
        RAIN,
        THUNDER;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean matches(WorldView world) {
            switch (this) {
                case CLEAR:
                    return !world.isRaining() && !world.isThundering();
                case RAIN:
                    return world.isRaining();
                default:
                    return world.isThundering();
            }
        }

        public static Weather byName(String name) {
            for (Weather weather : values()) {
                if (weather.serializedName().equals(name.toLowerCase(Locale.ROOT))) {
                    return weather;
                }
            }
            return null;
        }
    }

    public WeatherCondition {
        Objects.requireNonNull(weather, "weather");
    }

    public static WeatherCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String name = JsonFields.requireToken(obj, "weather", ctx);
        Weather weather = Weather.byName(name);
        if (weather == null) {
            throw ctx.at("weather").fail("Unknown weather '" + name + "'; expected clear, rain or thunder");
        }
        return new WeatherCondition(weather);
    }

    @Override
    public boolean test(EvalContext ctx) {
        return weather.matches(ctx.world());
    }

    @Override
    public String describe() {
        return "Weather is " + weather.serializedName();
    }
}
