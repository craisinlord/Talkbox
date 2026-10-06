package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

record TextureRef(TbId id, String name, ParseContext at) {
    static final String MARK = "#";

    static TextureRef of(TbId id) {
        return new TextureRef(id, null, null);
    }

    static TextureRef parse(JsonElement element, ParseContext ctx) throws ContentException {
        String text = JsonFields.asString(element, ctx).trim();
        if (!text.startsWith(MARK)) {
            return new TextureRef(JsonFields.parseId(text, ctx), null, ctx);
        }
        String name = text.substring(MARK.length());
        if (!Palette.isValidToken(name)) {
            throw ctx.fail("Invalid texture name '" + text + "' (use a-z, 0-9, _ - . after the " + MARK + ")");
        }
        return new TextureRef(null, name, ctx);
    }

    static TextureRef parse(JsonObject parent, String key, ParseContext ctx, TextureRef fallback) throws ContentException {
        JsonElement element = parent.get(key);
        return element == null || element.isJsonNull() ? fallback : parse(element, ctx.at(key));
    }
}
