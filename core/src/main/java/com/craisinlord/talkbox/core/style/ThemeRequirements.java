package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

public final class ThemeRequirements {
    public static final String REQUIRES = "requires";

    private ThemeRequirements() {}

    public static boolean met(String text, Predicate<TbId> exists) {
        if (!text.contains(REQUIRES)) {
            return true;
        }
        JsonElement root;
        try {
            root = JsonParser.parseString(text);
        } catch (JsonParseException e) {
            return true;
        }
        if (!root.isJsonObject()) {
            return true;
        }
        JsonObject theme = root.getAsJsonObject();
        for (JsonElement element : needed(theme)) {
            String file = element.isJsonPrimitive() ? element.getAsString() : "";
            if (file.startsWith(TextureRef.MARK)) {
                file = lookUp(file, theme.get(TextureNames.TEXTURES));
                if (file == null) {
                    continue;
                }
            }
            TbId id = TbId.tryParse(file, TbId.DEFAULT_NAMESPACE);
            if (id == null || !exists.test(id)) {
                return false;
            }
        }
        return true;
    }

    static void check(JsonObject theme, TextureNames ownTextures, ParseContext ctx) throws ContentException {
        for (JsonElement element : needed(theme)) {
            if (StyleJson.isString(element) && element.getAsString().startsWith(TextureRef.MARK)) {
                TextureRef ref = TextureRef.parse(element, ctx.at(REQUIRES));
                if (ownTextures.find(ref) == null) {
                    throw ref.at().fail("'" + element.getAsString() + "' must be in the \"" + TextureNames.TEXTURES + "\" of this file");
                }
            }
        }
    }

    private static JsonArray needed(JsonObject theme) {
        JsonElement requires = theme.get(REQUIRES);
        if (requires != null && requires.isJsonArray()) {
            return requires.getAsJsonArray();
        }
        JsonArray single = new JsonArray();
        if (requires != null && !requires.isJsonNull()) {
            single.add(requires);
        }
        return single;
    }

    private static String lookUp(String reference, JsonElement textures) {
        if (textures == null || !textures.isJsonObject()) {
            return null;
        }
        Set<String> seen = new HashSet<>();
        String current = reference;
        while (current != null && current.startsWith(TextureRef.MARK) && seen.add(current)) {
            JsonElement next = textures.getAsJsonObject().get(current.substring(TextureRef.MARK.length()));
            current = StyleJson.isString(next) ? next.getAsString().trim() : null;
        }
        return current == null || current.startsWith(TextureRef.MARK) ? null : current;
    }
}
