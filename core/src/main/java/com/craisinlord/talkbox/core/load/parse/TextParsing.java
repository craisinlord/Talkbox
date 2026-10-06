package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;

public final class TextParsing {
    public static final String TEXT = "text";
    public static final String TRANSLATE = "translate";
    public static final String FALLBACK = "fallback";
    public static final String VALUES = "values";
    public static final int MAX_VALUES = 16;

    private TextParsing() {}

    public static TextSource text(JsonElement json, ParseContext ctx) throws ContentException {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            return TextSource.literal(json.getAsString());
        }
        if (json != null && json.isJsonObject()) {
            ContentFields fields = ContentFields.of(json, ctx, TRANSLATE, FALLBACK, VALUES);
            TextSource result = translated(fields);
            fields.finish();
            return result;
        }
        throw ctx.fail("Expected text: a string or {\"translate\": \"key\", \"fallback\": \"...\"}");
    }

    public static TextSource inline(ContentFields fields) throws ContentException {
        boolean hasText = fields.has(TEXT);
        boolean hasTranslate = fields.has(TRANSLATE);
        if (hasText && hasTranslate) {
            throw fields.ctx().fail("Use either \"text\" or \"translate\", not both");
        }
        if (hasTranslate) {
            return translated(fields);
        }
        if (fields.has(FALLBACK)) {
            fields.at(FALLBACK).warn("\"fallback\" only applies together with \"translate\"");
        }
        if (fields.has(VALUES)) {
            fields.at(VALUES).warn("\"values\" only applies together with \"translate\"");
        }
        return fields.requireText(TEXT);
    }

    private static TextSource translated(ContentFields fields) throws ContentException {
        String key = fields.requireString(TRANSLATE);
        if (key.isBlank()) {
            throw fields.at(TRANSLATE).fail("Translation key must not be empty");
        }
        return new TextSource.Translated(key, fields.optString(FALLBACK), values(fields));
    }

    private static List<String> values(ContentFields fields) throws ContentException {
        if (!fields.has(VALUES)) {
            return List.of();
        }
        ParseContext ctx = fields.at(VALUES);
        JsonElement json = fields.get(VALUES);
        if (!json.isJsonArray()) {
            return List.of(value(json, ctx));
        }
        JsonArray array = json.getAsJsonArray();
        if (array.size() > MAX_VALUES) {
            throw ctx.fail("At most " + MAX_VALUES + " values");
        }
        List<String> values = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            values.add(value(array.get(i), ctx.at(i)));
        }
        return values;
    }

    private static String value(JsonElement json, ParseContext ctx) throws ContentException {
        String text = JsonFields.asString(json, ctx);
        if (ValueTags.parse(text).isEmpty()) {
            throw ctx.fail("'" + text + "' is not a value tag; write it like a tag without its brackets, such as \"var=player.coins\"");
        }
        return text.strip();
    }
}
