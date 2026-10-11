package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

public final class LogicJson {
    private LogicJson() {}

    public static List<TbId> requireIds(JsonObject obj, String key, String defaultNamespace, ParseContext ctx) throws ContentException {
        JsonElement json = JsonFields.require(obj, key, ctx);
        ParseContext at = ctx.at(key);
        List<TbId> ids = new ArrayList<>();
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            if (array.isEmpty()) {
                throw at.fail("Expected at least one id");
            }
            for (int i = 0; i < array.size(); i++) {
                ids.add(JsonFields.parseId(JsonFields.asToken(array.get(i), at.at(i)), defaultNamespace, at.at(i)));
            }
        } else {
            ids.add(JsonFields.parseId(JsonFields.asToken(json, at), defaultNamespace, at));
        }
        return List.copyOf(ids);
    }

    public static ItemMatcher requireItem(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        String text = JsonFields.requireToken(obj, key, ctx);
        ItemMatcher parsed;
        try {
            parsed = ItemMatcher.parse(text, ContextRefs.MINECRAFT);
        } catch (IllegalArgumentException e) {
            throw ctx.at(key).fail("Invalid item '" + text + "'");
        }
        return new ItemMatcher(parsed.id(), parsed.tag(), components(obj, ctx));
    }

    public static String components(JsonObject obj, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "components")) {
            return null;
        }
        JsonElement json = obj.get("components");
        if (JsonFields.isString(json)) {
            return JsonFields.asToken(json, ctx.at("components"));
        }
        if (json.isJsonObject()) {
            return json.toString();
        }
        throw ctx.at("components").fail("Expected a string or object but found " + json);
    }

    public static VariableRef requireVariable(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        String text = JsonFields.requireToken(obj, key, ctx);
        try {
            VariableRef ref = VariableRef.parse(text, VariableScope.PLAYER);
            if (ref.name().startsWith(".") || ref.name().endsWith(".")) {
                throw new IllegalArgumentException(text);
            }
            return ref;
        } catch (IllegalArgumentException e) {
            throw ctx.at(key).fail("Invalid variable '" + text + "'");
        }
    }

    public static Value requireValue(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        return value(JsonFields.require(obj, key, ctx), ctx.at(key));
    }

    public static Value value(JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive()) {
            JsonPrimitive primitive = json.getAsJsonPrimitive();
            if (primitive.isBoolean()) {
                return Value.of(primitive.getAsBoolean());
            }
            if (primitive.isNumber()) {
                return Value.of(primitive.getAsDouble());
            }
            return Value.of(primitive.getAsString());
        }
        throw ctx.fail("Expected a number, boolean or string but found " + json);
    }

    public static String describeValue(Value value) {
        return value instanceof Value.Text ? "'" + value.asString() + "'" : value.asString();
    }
}
