package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.parse.TextParsing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class ObjectiveJson {
    private ObjectiveJson() {}

    public static IdMatcher matcher(JsonObject json, String key, String defaultNamespace, ParseContext ctx) throws ContentException {
        IdMatcher value = optMatcher(json, key, defaultNamespace, ctx);
        if (value == null) {
            throw JsonFields.missing(key, ctx);
        }
        return value;
    }

    public static IdMatcher optMatcher(JsonObject json, String key, String defaultNamespace, ParseContext ctx) throws ContentException {
        String text = JsonFields.optString(json, key, null, ctx);
        if (text == null) {
            return null;
        }
        try {
            return IdMatcher.parse(text, defaultNamespace);
        } catch (IllegalArgumentException e) {
            throw ctx.at(key).fail("Invalid id or tag '" + text + "'");
        }
    }

    public static TextSource text(JsonElement element, ParseContext ctx) throws ContentException {
        return TextParsing.text(element, ctx);
    }

    public static TextSource optText(JsonObject json, String key, TextSource fallback, ParseContext ctx) throws ContentException {
        return JsonFields.has(json, key) ? text(json.get(key), ctx.at(key)) : fallback;
    }
}
