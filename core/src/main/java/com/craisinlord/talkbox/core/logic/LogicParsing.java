package com.craisinlord.talkbox.core.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

public final class LogicParsing {
    public static final TbId EXPRESSION = TbId.talkbox("expression");
    public static final TbId ALL = TbId.talkbox("all");
    public static final TbId ANY = TbId.talkbox("any");
    public static final TbId NOT = TbId.talkbox("not");

    private LogicParsing() {}

    public static Condition parseCondition(JsonElement json, ParseContext ctx) throws ContentException {
        if (json == null || json.isJsonNull()) {
            return Condition.ALWAYS;
        }
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
            return json.getAsBoolean() ? Condition.ALWAYS : Condition.NEVER;
        }
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            String text = json.getAsString().trim();
            TbId asId = looksLikeId(text) ? TbId.tryParse(text, TbId.DEFAULT_NAMESPACE) : null;
            if (asId != null && TalkboxRegistries.CONDITIONS.contains(asId)) {
                return factory(asId, ctx).parse(new JsonObject(), ctx);
            }
            return factory(EXPRESSION, ctx).parse(json, ctx);
        }
        if (json.isJsonArray()) {
            return factory(ALL, ctx).parse(json, ctx);
        }
        if (json.isJsonObject()) {
            JsonObject obj = json.getAsJsonObject();
            if (!obj.has("type")) {
                if (obj.size() == 1 && obj.has("not")) {
                    return factory(NOT, ctx).parse(obj, ctx);
                }
                if (obj.size() == 1 && obj.has("all")) {
                    return factory(ALL, ctx).parse(obj.get("all"), ctx.at("all"));
                }
                if (obj.size() == 1 && obj.has("any")) {
                    return factory(ANY, ctx).parse(obj.get("any"), ctx.at("any"));
                }
                throw ctx.fail("Condition object needs a \"type\" field");
            }
            TbId type = parseType(obj, ctx);
            return factory(type, ctx).parse(obj, ctx);
        }
        throw ctx.fail("Unsupported condition value: " + json);
    }

    public static List<Condition> parseConditions(JsonArray array, ParseContext ctx) throws ContentException {
        List<Condition> result = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            result.add(parseCondition(array.get(i), ctx.at(i)));
        }
        return result;
    }

    public static Action parseAction(JsonElement json, ParseContext ctx) throws ContentException {
        if (json == null || json.isJsonNull()) {
            throw ctx.fail("Missing action");
        }
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            TbId id = TbId.tryParse(json.getAsString().trim(), TbId.DEFAULT_NAMESPACE);
            if (id == null) {
                throw ctx.fail("Invalid action id '" + json.getAsString() + "'");
            }
            ActionFactory f = TalkboxRegistries.ACTIONS.get(id).orElseThrow(() -> ctx.fail("Unknown action type '" + id + "'"));
            return f.parse(new JsonObject(), ctx);
        }
        if (json.isJsonObject()) {
            JsonObject obj = json.getAsJsonObject();
            TbId type = parseType(obj, ctx);
            ActionFactory f = TalkboxRegistries.ACTIONS.get(type).orElseThrow(() -> ctx.fail("Unknown action type '" + type + "'"));
            return f.parse(obj, ctx);
        }
        throw ctx.fail("Unsupported action value: " + json);
    }

    public static List<Action> parseActions(JsonElement json, ParseContext ctx) throws ContentException {
        List<Action> result = new ArrayList<>();
        if (json == null || json.isJsonNull()) {
            return result;
        }
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                result.add(parseAction(array.get(i), ctx.at(i)));
            }
        } else {
            result.add(parseAction(json, ctx));
        }
        return result;
    }

    private static TbId parseType(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonElement typeElement = obj.get("type");
        if (typeElement == null || !typeElement.isJsonPrimitive()) {
            throw JsonFields.missing("type", ctx);
        }
        TbId type = TbId.tryParse(typeElement.getAsString(), TbId.DEFAULT_NAMESPACE);
        if (type == null) {
            throw ctx.fail("Invalid type '" + typeElement.getAsString() + "'");
        }
        return type;
    }

    private static ConditionFactory factory(TbId id, ParseContext ctx) throws ContentException {
        return TalkboxRegistries.CONDITIONS.get(id).orElseThrow(() -> ctx.fail("Unknown condition type '" + id + "'"));
    }

    private static boolean looksLikeId(String text) {
        if (text.isEmpty()) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/' || c == ':')) {
                return false;
            }
        }
        return true;
    }
}
