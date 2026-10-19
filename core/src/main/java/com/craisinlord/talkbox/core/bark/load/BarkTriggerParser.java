package com.craisinlord.talkbox.core.bark.load;

import com.craisinlord.talkbox.core.addon.AddonBarks;
import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.trigger.TriggerTypeParser;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import com.craisinlord.talkbox.core.bark.BarkTriggerType;
import com.craisinlord.talkbox.core.logic.builtin.TimeCondition;
import com.craisinlord.talkbox.core.logic.builtin.WeatherCondition;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class BarkTriggerParser {
    public static final double MAX_RADIUS = 64.0;
    public static final int TICKS_PER_SECOND = 20;
    public static final double DEFAULT_IDLE_MIN_SECONDS = 30;
    public static final double DEFAULT_IDLE_MAX_SECONDS = 90;

    private static final String BUILT_IN = "proximity, idle, hit, item, time, weather, quest, dialogue_end or custom";

    private BarkTriggerParser() {}

    public static List<BarkTriggerSpec> parseAll(JsonElement json, ParseContext ctx) throws ContentException {
        List<BarkTriggerSpec> result = new ArrayList<>();
        if (json == null || json.isJsonNull()) {
            return result;
        }
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                result.add(parse(array.get(i), ctx.at(i)));
            }
        } else {
            result.add(parse(json, ctx));
        }
        return result;
    }

    public static BarkTriggerSpec parse(JsonElement json, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(json)) {
            return parseNamed(json.getAsString(), new JsonObject(), ctx, ctx);
        }
        JsonObject obj = JsonFields.object(json, ctx);
        return parseNamed(JsonFields.requireToken(obj, "type", ctx), obj, ctx, ctx.at("type"));
    }

    private static BarkTriggerSpec parseNamed(String name, JsonObject obj, ParseContext ctx, ParseContext at) throws ContentException {
        Optional<TbId> addon = AddonTypes.idOf(name);
        return addon.isPresent() ? addon(addon.get(), obj, ctx, at) : parseObject(typeOf(name, at), obj, ctx);
    }

    private static BarkTriggerSpec addon(TbId type, JsonObject obj, ParseContext ctx, ParseContext at) throws ContentException {
        TriggerTypeParser parser = AddonTypes.BARK_TRIGGERS.get(type).orElseThrow(() -> at.fail("Unknown bark trigger '" + type
                + "'; is the mod '" + type.namespace() + "' installed? Built-in triggers: " + BUILT_IN));
        return AddonBarks.parse(type, parser, obj, radius(obj, BarkTriggerSpec.DEFAULT_AMBIENT_RADIUS, ctx), ctx);
    }

    private static BarkTriggerType typeOf(String name, ParseContext ctx) throws ContentException {
        return BarkTriggerType.byName(name).orElseThrow(() -> ctx.fail("Unknown bark trigger '" + name + "'; expected " + BUILT_IN));
    }

    private static BarkTriggerSpec parseObject(BarkTriggerType type, JsonObject obj, ParseContext ctx) throws ContentException {
        switch (type) {
            case PROXIMITY:
                return proximity(obj, ctx);
            case IDLE:
                return idle(obj, ctx);
            case HIT:
                JsonFields.warnUnknown(obj, ctx, List.of("type"));
                return new BarkTriggerSpec.Hit();
            case ITEM:
                return item(obj, ctx);
            case TIME:
                return time(obj, ctx);
            case WEATHER:
                return weather(obj, ctx);
            case QUEST:
                return quest(obj, ctx);
            case DIALOGUE_END:
                return dialogueEnd(obj, ctx);
            default:
                return custom(obj, ctx);
        }
    }

    private static BarkTriggerSpec proximity(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "radius", "on"));
        double radius = radius(obj, BarkTriggerSpec.DEFAULT_PROXIMITY_RADIUS, ctx);
        String on = JsonFields.optToken(obj, "on", "enter", ctx).toLowerCase(Locale.ROOT);
        if (!on.equals("enter") && !on.equals("leave")) {
            throw ctx.at("on").fail("Expected \"enter\" or \"leave\" but found '" + on + "'");
        }
        return new BarkTriggerSpec.Proximity(radius, on.equals("leave"));
    }

    private static BarkTriggerSpec idle(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "radius", "interval"));
        double radius = radius(obj, BarkTriggerSpec.DEFAULT_IDLE_RADIUS, ctx);
        double min = DEFAULT_IDLE_MIN_SECONDS;
        double max = DEFAULT_IDLE_MAX_SECONDS;
        JsonElement interval = obj.get("interval");
        if (interval != null && !interval.isJsonNull()) {
            ParseContext at = ctx.at("interval");
            if (interval.isJsonArray()) {
                JsonArray range = interval.getAsJsonArray();
                if (range.size() != 2) {
                    throw at.fail("\"interval\" must be a number of seconds or [min, max]");
                }
                min = JsonFields.asNumber(range.get(0), at.at(0));
                max = JsonFields.asNumber(range.get(1), at.at(1));
            } else {
                min = JsonFields.asNumber(interval, at);
                max = min;
            }
            if (!(min > 0) || max < min) {
                throw at.fail("Idle interval must be above 0 seconds with min <= max");
            }
        }
        return new BarkTriggerSpec.Idle(radius, seconds(min), seconds(max));
    }

    private static BarkTriggerSpec item(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "item", "mode", "radius"));
        String text = JsonFields.requireToken(obj, "item", ctx);
        ItemMatcher matcher;
        try {
            matcher = ItemMatcher.parse(text, "minecraft");
        } catch (IllegalArgumentException e) {
            throw ctx.at("item").fail("Invalid item '" + text + "' (use an item id or #tag)");
        }
        String modeName = JsonFields.optToken(obj, "mode", "any", ctx).toUpperCase(Locale.ROOT);
        BarkTriggerSpec.ItemMode mode;
        try {
            mode = BarkTriggerSpec.ItemMode.valueOf(modeName);
        } catch (IllegalArgumentException e) {
            throw ctx.at("mode").fail("Expected \"held\", \"dropped\" or \"any\"");
        }
        return new BarkTriggerSpec.Item(matcher, mode, radius(obj, BarkTriggerSpec.DEFAULT_ITEM_RADIUS, ctx));
    }

    private static BarkTriggerSpec time(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "phase", "radius"));
        TimeCondition.Period phase = null;
        if (JsonFields.has(obj, "phase")) {
            String name = JsonFields.requireToken(obj, "phase", ctx);
            phase = TimeCondition.Period.byName(name);
            if (phase == null) {
                throw ctx.at("phase").fail("Unknown phase '" + name + "'; expected dawn, day, dusk or night");
            }
        }
        return new BarkTriggerSpec.Time(phase, radius(obj, BarkTriggerSpec.DEFAULT_AMBIENT_RADIUS, ctx));
    }

    private static BarkTriggerSpec weather(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "to", "radius"));
        WeatherCondition.Weather to = null;
        if (JsonFields.has(obj, "to")) {
            String name = JsonFields.requireToken(obj, "to", ctx);
            to = WeatherCondition.Weather.byName(name);
            if (to == null) {
                throw ctx.at("to").fail("Unknown weather '" + name + "'; expected clear, rain or thunder");
            }
        }
        return new BarkTriggerSpec.Weather(to, radius(obj, BarkTriggerSpec.DEFAULT_AMBIENT_RADIUS, ctx));
    }

    private static BarkTriggerSpec quest(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "quest", "state", "stage", "radius"));
        TbId quest = JsonFields.optId(obj, "quest", ctx.defaultNamespace(), ctx);
        QuestState state = null;
        if (JsonFields.has(obj, "state")) {
            String name = JsonFields.requireToken(obj, "state", ctx);
            state = QuestState.byName(name).orElseThrow(() -> ctx.at("state").fail(
                    "Unknown quest state '" + name + "'; expected active, completed, turned_in or failed"));
            if (state == QuestState.NOT_STARTED) {
                throw ctx.at("state").fail("Quests never change to not_started");
            }
        }
        String stage = JsonFields.optToken(obj, "stage", null, ctx);
        return new BarkTriggerSpec.Quest(quest, state, stage, radius(obj, BarkTriggerSpec.DEFAULT_AMBIENT_RADIUS, ctx));
    }

    private static BarkTriggerSpec dialogueEnd(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "outcome", "dialogue"));
        Set<String> outcomes = new LinkedHashSet<>();
        JsonElement outcome = obj.get("outcome");
        if (outcome != null && !outcome.isJsonNull()) {
            ParseContext at = ctx.at("outcome");
            if (outcome.isJsonArray()) {
                JsonArray array = outcome.getAsJsonArray();
                for (int i = 0; i < array.size(); i++) {
                    outcomes.add(JsonFields.asToken(array.get(i), at.at(i)).toLowerCase(Locale.ROOT));
                }
            } else {
                outcomes.add(JsonFields.asToken(outcome, at).toLowerCase(Locale.ROOT));
            }
        }
        return new BarkTriggerSpec.DialogueEnd(outcomes, JsonFields.optId(obj, "dialogue", ctx.defaultNamespace(), ctx));
    }

    private static BarkTriggerSpec custom(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "event", "radius"));
        if (!JsonFields.has(obj, "event")) {
            throw ctx.fail("A custom trigger needs an \"event\" id");
        }
        TbId event = JsonFields.requireId(obj, "event", ctx.defaultNamespace(), ctx);
        return new BarkTriggerSpec.Custom(event, radius(obj, BarkTriggerSpec.DEFAULT_AMBIENT_RADIUS, ctx));
    }

    private static double radius(JsonObject obj, double fallback, ParseContext ctx) throws ContentException {
        double radius = JsonFields.optDouble(obj, "radius", fallback, ctx);
        if (!(radius > 0) || radius > MAX_RADIUS) {
            throw ctx.at("radius").fail("Radius must be above 0 and at most " + (int) MAX_RADIUS + " blocks");
        }
        return radius;
    }

    static int seconds(double seconds) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, Math.round(seconds * TICKS_PER_SECOND)));
    }
}
