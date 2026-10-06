package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

record PanelScope(ColorResolver colors, TextureNames textures, boolean open) {
    private static final int WHITE = 0xFFFFFFFF;

    TbId texture(TextureRef ref) throws ContentException {
        if (!open) {
            return textures.require(ref);
        }
        TbId id = textures.find(ref);
        return id == null ? LayeredPanel.WHITE : id;
    }

    int color(JsonObject json, String key, ParseContext ctx) throws ContentException {
        JsonElement element = json.get(key);
        if (open && StyleJson.isString(element) && Palette.isValidToken(element.getAsString().trim())) {
            return colors.resolveOr(element.getAsString(), WHITE);
        }
        return StyleJson.color(json, key, ctx, WHITE, colors);
    }
}
