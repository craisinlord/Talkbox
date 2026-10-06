package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.google.gson.JsonElement;

public final class ItemParsing {
    private static final String MINECRAFT = "minecraft";

    private ItemParsing() {}

    public static ItemMatcher matcher(JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            String text = json.getAsString().trim();
            boolean tag = text.startsWith("#");
            return new ItemMatcher(id(tag ? text.substring(1) : text, ctx), tag, null);
        }
        ContentFields fields = ContentFields.of(json, ctx, "item", "tag", "components");
        boolean hasItem = fields.has("item");
        if (hasItem == fields.has("tag")) {
            throw ctx.fail("Give exactly one of \"item\" or \"tag\"");
        }
        String key = hasItem ? "item" : "tag";
        String value = fields.requireString(key);
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        ItemMatcher matcher = new ItemMatcher(id(value, fields.at(key)), !hasItem, components(fields));
        fields.finish();
        return matcher;
    }

    public static ItemStackSpec stack(JsonElement json, ParseContext ctx) throws ContentException {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            return ItemStackSpec.of(id(json.getAsString(), ctx), 1);
        }
        ContentFields fields = ContentFields.of(json, ctx, "item", "count", "components");
        int count = fields.optInt("count", 1);
        if (count < 1) {
            throw fields.at("count").fail("Count must be at least 1");
        }
        ItemStackSpec spec = new ItemStackSpec(id(fields.requireString("item"), fields.at("item")), count, components(fields));
        fields.finish();
        return spec;
    }

    private static String components(ContentFields fields) throws ContentException {
        if (!fields.has("components")) {
            return null;
        }
        JsonElement value = fields.get("components");
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            return value.getAsString();
        }
        if (value.isJsonObject()) {
            return value.toString();
        }
        throw fields.at("components").fail("\"components\" must be an object or a string");
    }

    private static TbId id(String text, ParseContext ctx) throws ContentException {
        TbId id = TbId.tryParse(text.trim(), MINECRAFT);
        if (id == null) {
            throw ctx.fail("Invalid item id '" + text + "'");
        }
        return id;
    }
}
