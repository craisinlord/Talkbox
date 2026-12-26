package com.craisinlord.talkbox.core.trigger.load;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.trigger.TriggerMatcher;
import com.craisinlord.talkbox.core.api.trigger.TriggerTypeParser;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.trigger.IdMatcher;
import com.craisinlord.talkbox.core.trigger.PieceRegion;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerEventType;
import com.craisinlord.talkbox.core.world.AreaParser;
import com.craisinlord.talkbox.core.world.LocalArea;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TriggerEventParser {
    private TriggerEventParser() {}

    public static TriggerEvent parse(JsonElement json, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(json)) {
            TbId addon = AddonTypes.idOf(json.getAsString()).orElse(null);
            return addon != null ? addon(addon, new JsonObject(), ctx, ctx) : parseObject(typeOf(json.getAsString(), ctx), new JsonObject(), ctx);
        }
        JsonObject obj = JsonFields.object(json, ctx);
        String name = JsonFields.requireToken(obj, "type", ctx);
        TbId addon = AddonTypes.idOf(name).orElse(null);
        return addon != null ? addon(addon, obj, ctx, ctx.at("type")) : parseObject(typeOf(name, ctx.at("type")), obj, ctx);
    }

    private static TriggerEvent addon(TbId type, JsonObject obj, ParseContext ctx, ParseContext at) throws ContentException {
        TriggerTypeParser parser = AddonTypes.TRIGGERS.get(type).orElseThrow(() -> at.fail("Unknown trigger event '" + type
                + "'; is the mod '" + type.namespace() + "' installed? Built-in events: " + TriggerEventType.names()));
        TriggerMatcher matcher;
        try {
            matcher = parser.parse(obj.deepCopy(), ctx);
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.TRIGGER, type, e);
            throw ctx.fail("The trigger event " + type + " of the mod '" + type.namespace() + "' could not be read: " + e);
        }
        if (matcher == null) {
            throw ctx.fail("The mod '" + type.namespace() + "' returned nothing for " + type);
        }
        return new TriggerEvent.Addon(type, matcher);
    }

    private static TriggerEventType typeOf(String name, ParseContext ctx) throws ContentException {
        return TriggerEventType.byName(name).orElseThrow(() -> ctx.fail("Unknown trigger event '" + name + "'; expected one of "
                + TriggerEventType.names()));
    }

    private static TriggerEvent parseObject(TriggerEventType type, JsonObject obj, ParseContext ctx) throws ContentException {
        switch (type) {
            case REGION:
                return region(obj, ctx);
            case ITEM_USE:
                return itemUse(obj, ctx);
            case FIRST_JOIN:
            case JOIN:
                only(obj, ctx);
                return new TriggerEvent.Join(type == TriggerEventType.FIRST_JOIN);
            case ADVANCEMENT:
                JsonFields.warnUnknown(obj, ctx, List.of("type", "advancement"));
                return new TriggerEvent.Advancement(JsonFields.optId(obj, "advancement", "minecraft", ctx));
            case QUEST:
                return quest(obj, ctx);
            case DEATH:
                JsonFields.warnUnknown(obj, ctx, List.of("type", "damage", "killer"));
                return new TriggerEvent.Death(matcher(obj, "damage", "minecraft", false, ctx), matcher(obj, "killer", "minecraft", false, ctx));
            case RESPAWN:
                only(obj, ctx);
                return new TriggerEvent.Respawn();
            case DIMENSION_CHANGE:
                JsonFields.warnUnknown(obj, ctx, List.of("type", "from", "to"));
                return new TriggerEvent.DimensionChange(JsonFields.optId(obj, "from", "minecraft", ctx),
                        JsonFields.optId(obj, "to", "minecraft", ctx));
            case SLEEP:
                return sleep(obj, ctx);
            case KILL:
                JsonFields.warnUnknown(obj, ctx, List.of("type", "entity"));
                return new TriggerEvent.Kill(matcher(obj, "entity", "minecraft", false, ctx));
            case FLAG:
                return flag(obj, ctx);
            case AFFINITY_TIER:
                return affinityTier(obj, ctx);
            case NPC_DIED:
                JsonFields.warnUnknown(obj, ctx, List.of("type", "npc", "by_player"));
                return new TriggerEvent.NpcDied(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx),
                        JsonFields.optBool(obj, "by_player", false, ctx));
            case NPC_RESPAWNED:
                JsonFields.warnUnknown(obj, ctx, List.of("type", "npc"));
                return new TriggerEvent.NpcRespawned(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx));
            default:
                return custom(obj, ctx);
        }
    }

    private static void only(JsonObject obj, ParseContext ctx) {
        JsonFields.warnUnknown(obj, ctx, List.of("type"));
    }

    private static TriggerEvent region(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "on", "dimension", STRUCTURE, PIECE, AreaParser.BOX, AreaParser.SPHERE));
        String on = JsonFields.optToken(obj, "on", "enter", ctx).toLowerCase(Locale.ROOT);
        if (!on.equals("enter") && !on.equals("leave")) {
            throw ctx.at("on").fail("Expected \"enter\" or \"leave\" but found '" + on + "'");
        }
        TbId dimension = JsonFields.optId(obj, "dimension", "minecraft", ctx);
        if (JsonFields.has(obj, STRUCTURE)) {
            return new TriggerEvent.Region(null, dimension, on.equals("leave"), pieceRegion(obj, ctx));
        }
        if (JsonFields.has(obj, PIECE)) {
            throw ctx.at(PIECE).fail("\"piece\" needs a \"structure\"; without one, \"box\" and \"sphere\" are world coordinates");
        }
        return new TriggerEvent.Region(AreaParser.parse(obj, ctx), dimension, on.equals("leave"));
    }

    private static final String STRUCTURE = "structure";
    private static final String PIECE = "piece";

    private static PieceRegion pieceRegion(JsonObject obj, ParseContext ctx) throws ContentException {
        IdMatcher structure = matcher(obj, STRUCTURE, "minecraft", true, ctx);
        PieceMatcher piece = JsonFields.has(obj, PIECE) ? pieces(obj.get(PIECE), ctx.at(PIECE)) : null;
        boolean box = JsonFields.has(obj, AreaParser.BOX);
        boolean sphere = JsonFields.has(obj, AreaParser.SPHERE);
        if (box && sphere) {
            throw ctx.fail("A piece region takes \"box\" or \"sphere\", not both");
        }
        LocalArea area = box ? localBox(obj.get(AreaParser.BOX), ctx.at(AreaParser.BOX))
                : sphere ? localSphere(obj.get(AreaParser.SPHERE), ctx.at(AreaParser.SPHERE)) : null;
        return new PieceRegion(structure, piece, area);
    }

    public static PieceMatcher pieces(JsonElement json, ParseContext ctx) throws ContentException {
        List<String> texts = new ArrayList<>();
        if (json != null && json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            if (array.isEmpty()) {
                throw ctx.fail("Expected at least one template id");
            }
            for (int i = 0; i < array.size(); i++) {
                texts.add(JsonFields.asToken(array.get(i), ctx.at(i)));
            }
        } else {
            texts.add(JsonFields.asToken(json, ctx));
        }
        try {
            return PieceMatcher.of(texts);
        } catch (IllegalArgumentException e) {
            throw ctx.fail("Invalid piece: " + e.getMessage() + " (use a template id, a list, or a prefix ending in *)");
        }
    }

    private static LocalArea localBox(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject box = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(box, ctx, List.of("from", "to"));
        double[] from = offset(JsonFields.require(box, "from", ctx), ctx.at("from"));
        double[] to = offset(JsonFields.require(box, "to", ctx), ctx.at("to"));
        return new LocalArea.Box(from[0], from[1], from[2], to[0], to[1], to[2]);
    }

    private static LocalArea localSphere(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject sphere = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(sphere, ctx, List.of("center", "radius"));
        double[] center = JsonFields.has(sphere, "center") ? offset(sphere.get("center"), ctx.at("center")) : new double[3];
        double radius = JsonFields.requireDouble(sphere, "radius", ctx);
        if (!(radius > 0) || radius > AreaParser.MAX_RADIUS) {
            throw ctx.at("radius").fail("Radius must be above 0 and at most " + (int) AreaParser.MAX_RADIUS + " blocks");
        }
        return new LocalArea.Sphere(center[0], center[1], center[2], radius);
    }

    private static double[] offset(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        if (array.size() != 3) {
            throw ctx.fail("Expected [x, y, z]");
        }
        double[] result = new double[3];
        for (int i = 0; i < 3; i++) {
            result[i] = JsonFields.asNumber(array.get(i), ctx.at(i));
            if (Math.abs(result[i]) > AreaParser.MAX_RADIUS) {
                throw ctx.at(i).fail("An offset inside a piece must be within " + (int) AreaParser.MAX_RADIUS + " blocks");
            }
        }
        return result;
    }

    private static TriggerEvent itemUse(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "item", "sneaking"));
        if (!JsonFields.has(obj, "item")) {
            throw ctx.fail("An item_use trigger needs an \"item\" (an item id or #tag)");
        }
        IdMatcher item = matcher(obj, "item", "minecraft", true, ctx);
        Boolean sneaking = JsonFields.has(obj, "sneaking") ? JsonFields.asBool(obj.get("sneaking"), ctx.at("sneaking")) : null;
        return new TriggerEvent.ItemUse(item, sneaking);
    }

    private static final List<String> QUEST_REASONS = List.of("time_limit", "condition", "requested", Occurrence.QuestChanged.ABANDONED);

    private static TriggerEvent quest(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "quest", "state", "stage", "reason", "repeat"));
        TbId quest = JsonFields.optId(obj, "quest", ctx.defaultNamespace(), ctx);
        QuestState state = null;
        String reason = JsonFields.optToken(obj, "reason", null, ctx);
        if (reason != null && !QUEST_REASONS.contains(reason)) {
            throw ctx.at("reason").fail("Unknown quest reason '" + reason + "'; expected " + String.join(", ", QUEST_REASONS));
        }
        if (JsonFields.has(obj, "state")) {
            String name = JsonFields.requireToken(obj, "state", ctx);
            if (Occurrence.QuestChanged.ABANDONED.equals(name)) {
                state = QuestState.NOT_STARTED;
                reason = Occurrence.QuestChanged.ABANDONED;
            } else {
                state = QuestState.byName(name).orElseThrow(() -> ctx.at("state").fail(
                        "Unknown quest state '" + name + "'; expected active, completed, turned_in, failed or abandoned"));
                if (state == QuestState.NOT_STARTED) {
                    throw ctx.at("state").fail("Quests never change to not_started (use \"abandoned\")");
                }
            }
        }
        Boolean repeat = JsonFields.has(obj, "repeat") ? JsonFields.optBool(obj, "repeat", false, ctx) : null;
        if (repeat != null && state != null && state != QuestState.TURNED_IN) {
            ctx.at("repeat").warn("\"repeat\" only matters for \"state\": \"turned_in\"");
        }
        return new TriggerEvent.Quest(quest, state, JsonFields.optToken(obj, "stage", null, ctx), reason, repeat);
    }

    private static TriggerEvent sleep(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "phase"));
        String phase = JsonFields.optToken(obj, "phase", "wake", ctx).toLowerCase(Locale.ROOT);
        if (!phase.equals("wake") && !phase.equals("start")) {
            throw ctx.at("phase").fail("Expected \"wake\" or \"start\" but found '" + phase + "'");
        }
        return new TriggerEvent.Sleep(phase.equals("start"));
    }

    private static TriggerEvent flag(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "variable", "to"));
        String text = JsonFields.requireToken(obj, "variable", ctx);
        VariableRef ref;
        try {
            ref = VariableRef.parse(text, VariableScope.PLAYER);
        } catch (IllegalArgumentException e) {
            throw ctx.at("variable").fail("Invalid variable '" + text + "': " + e.getMessage());
        }
        if (ref.scope() != VariableScope.PLAYER && ref.scope() != VariableScope.GLOBAL && ref.scope() != VariableScope.VILLAGE
                && ref.scope() != VariableScope.TEAM) {
            throw ctx.at("variable").fail("A flag trigger watches a player.*, team.*, village.* or global.* variable, not '" + text + "'");
        }
        Value to = null;
        if (JsonFields.has(obj, "to")) {
            JsonElement value = obj.get("to");
            if (!value.isJsonPrimitive()) {
                throw ctx.at("to").fail("\"to\" must be true, false, a number or a string");
            }
            JsonPrimitive primitive = value.getAsJsonPrimitive();
            to = primitive.isBoolean() ? Value.of(primitive.getAsBoolean())
                    : primitive.isNumber() ? Value.of(primitive.getAsDouble())
                    : Value.of(primitive.getAsString());
        }
        return new TriggerEvent.Flag(ref, to);
    }

    private static TriggerEvent affinityTier(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "npc", "tier", "direction"));
        String direction = JsonFields.optToken(obj, "direction", "any", ctx).toLowerCase(Locale.ROOT);
        TriggerEvent.Direction parsed;
        switch (direction) {
            case "up":
                parsed = TriggerEvent.Direction.UP;
                break;
            case "down":
                parsed = TriggerEvent.Direction.DOWN;
                break;
            case "any":
                parsed = TriggerEvent.Direction.ANY;
                break;
            default:
                throw ctx.at("direction").fail("Expected \"up\", \"down\" or \"any\" but found '" + direction + "'");
        }
        return new TriggerEvent.AffinityTier(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx), JsonFields.optToken(obj, "tier", null, ctx),
                parsed);
    }

    private static TriggerEvent custom(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(obj, ctx, List.of("type", "event"));
        if (!JsonFields.has(obj, "event")) {
            throw ctx.fail("A custom trigger needs an \"event\" id");
        }
        return new TriggerEvent.Custom(JsonFields.requireId(obj, "event", ctx.defaultNamespace(), ctx));
    }

    private static IdMatcher matcher(JsonObject obj, String key, String namespace, boolean required, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, key)) {
            if (required) {
                throw ctx.fail("Missing \"" + key + "\"");
            }
            return null;
        }
        String text = JsonFields.requireToken(obj, key, ctx);
        try {
            return IdMatcher.parse(text, namespace);
        } catch (IllegalArgumentException e) {
            throw ctx.at(key).fail("Invalid id '" + text + "' (use an id or #tag)");
        }
    }
}
