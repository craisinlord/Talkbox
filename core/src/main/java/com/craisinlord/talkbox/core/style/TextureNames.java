package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

record TextureNames(Map<String, TextureRef> values) {
    static final String TEXTURES = "textures";
    static final TextureNames EMPTY = new TextureNames(Map.of());

    static TextureNames parse(JsonObject theme, ParseContext ctx) throws ContentException {
        JsonObject json = StyleJson.optionalObject(theme, TEXTURES, ctx);
        if (json == null) {
            return EMPTY;
        }
        ParseContext namesCtx = ctx.at(TEXTURES);
        Map<String, TextureRef> values = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String name = entry.getKey();
            if (!Palette.isValidToken(name)) {
                throw namesCtx.at(name).fail("Invalid texture name '" + name + "' (use a-z, 0-9, _ - .)");
            }
            values.put(name, TextureRef.parse(entry.getValue(), namesCtx.at(name)));
        }
        return new TextureNames(values);
    }

    TextureNames overlay(TextureNames child) {
        if (child.values.isEmpty()) {
            return this;
        }
        Map<String, TextureRef> merged = new LinkedHashMap<>(values);
        merged.putAll(child.values);
        return new TextureNames(merged);
    }

    TbId find(TextureRef ref) throws ContentException {
        Set<String> seen = new LinkedHashSet<>();
        TextureRef current = ref;
        while (current != null && current.id() == null) {
            if (!seen.add(current.name())) {
                throw ref.at().fail("Texture names point at each other: #" + String.join(" -> #", seen) + " -> #" + current.name());
            }
            current = values.get(current.name());
        }
        return current == null ? null : current.id();
    }

    TbId require(TextureRef ref) throws ContentException {
        TbId id = find(ref);
        if (id == null) {
            String name = missingName(ref);
            throw ref.at().fail("Unknown texture '" + TextureRef.MARK + name + "', add \"" + name + "\" to \"" + TEXTURES + "\""
                    + Suggestions.didYouMean(name, values.keySet()));
        }
        return id;
    }

    void check(boolean open) throws ContentException {
        for (TextureRef ref : values.values()) {
            if (open) {
                find(ref);
            } else {
                require(ref);
            }
        }
    }

    private String missingName(TextureRef ref) {
        String name = ref.name();
        for (TextureRef next = values.get(name); next != null; next = values.get(name)) {
            name = next.name();
        }
        return name;
    }
}
