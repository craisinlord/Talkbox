package com.craisinlord.talkbox.core.client.content;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.present.layout.FontExtents;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class FontExtentsReader {
    static final float BASELINE = 7f;
    static final float SPACE_BELOW_BASELINE = 2f;
    static final float MAX_EXTENT = 64f;
    private static final float BITMAP_HEIGHT = 8f;
    private static final float TTF_SIZE = 11f;
    private static final float TTF_ASCENT = 0.8f;
    private static final float TTF_DESCENT = 0.25f;
    private static final String VANILLA = "minecraft";
    private static final Set<String> VANILLA_FONTS = Set.of("default", "uniform", "alt", "illageralt");
    private static final String VANILLA_INCLUDE = "include/";

    private final Map<TbId, JsonObject> sources;

    private FontExtentsReader(Map<TbId, JsonObject> sources) {
        this.sources = sources;
    }

    static Map<TbId, FontExtents> read(Map<TbId, JsonObject> sources) {
        FontExtentsReader reader = new FontExtentsReader(sources);
        Map<TbId, FontExtents> result = new HashMap<>();
        for (TbId id : sources.keySet()) {
            Found found = reader.font(id, new HashSet<>());
            FontExtents extents = found.letters != null ? found.letters : found.symbols;
            if (extents != null && !extents.equals(FontExtents.NONE)) {
                result.put(id, extents);
            }
        }
        return Map.copyOf(result);
    }

    private Found font(TbId id, Set<TbId> visited) {
        Found found = new Found();
        if (isVanilla(id)) {
            found.letters = FontExtents.NONE;
            return found;
        }
        JsonObject json = sources.get(id);
        JsonElement providers = json == null ? null : json.get("providers");
        if (providers == null || !providers.isJsonArray() || !visited.add(id)) {
            return found;
        }
        for (JsonElement provider : providers.getAsJsonArray()) {
            if (provider.isJsonObject()) {
                provider(provider.getAsJsonObject(), found, visited);
            }
        }
        visited.remove(id);
        return found;
    }

    private void provider(JsonObject json, Found found, Set<TbId> visited) {
        switch (kind(json)) {
            case "bitmap" -> bitmap(json, found);
            case "ttf" -> found.addLetters(ttf(json));
            case "unihex", "legacy_unicode" -> found.addLetters(FontExtents.NONE);
            case "reference" -> {
                TbId target = TbId.tryParse(string(json, "id"), VANILLA);
                if (target != null) {
                    Found other = font(target, visited);
                    found.addLetters(other.letters);
                    found.addSymbols(other.symbols);
                }
            }
            default -> {
            }
        }
    }

    private static void bitmap(JsonObject json, Found found) {
        float height = number(json.get("height"), BITMAP_HEIGHT);
        float ascent = number(json.get("ascent"), BASELINE);
        FontExtents extents = extents(ascent, height - ascent);
        if (hasLetters(json.get("chars"))) {
            found.addLetters(extents);
        } else {
            found.addSymbols(extents);
        }
    }

    private static FontExtents ttf(JsonObject json) {
        float size = number(json.get("size"), TTF_SIZE);
        float shift = 0f;
        JsonElement shifts = json.get("shift");
        if (shifts != null && shifts.isJsonArray() && shifts.getAsJsonArray().size() == 2) {
            shift = number(shifts.getAsJsonArray().get(1), 0f);
        }
        return extents((float) Math.ceil(size * TTF_ASCENT - shift), (float) Math.ceil(size * TTF_DESCENT + shift));
    }

    private static FontExtents extents(float ascent, float descent) {
        return new FontExtents(Math.min(MAX_EXTENT, ascent - BASELINE),
                Math.min(MAX_EXTENT, descent - SPACE_BELOW_BASELINE));
    }

    private static boolean hasLetters(JsonElement chars) {
        if (chars == null || !chars.isJsonArray()) {
            return false;
        }
        JsonArray rows = chars.getAsJsonArray();
        for (JsonElement row : rows) {
            if (row.isJsonPrimitive() && row.getAsString().chars().anyMatch(FontExtentsReader::isBasicLetter)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBasicLetter(int c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9';
    }

    private static boolean isVanilla(TbId id) {
        return VANILLA.equals(id.namespace())
                && (VANILLA_FONTS.contains(id.path()) || id.path().startsWith(VANILLA_INCLUDE));
    }

    private static String kind(JsonObject json) {
        String type = string(json, "type");
        int colon = type.indexOf(':');
        return colon < 0 ? type : type.substring(colon + 1);
    }

    private static String string(JsonObject json, String key) {
        JsonElement element = json.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }

    private static float number(JsonElement element, float fallback) {
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            return fallback;
        }
        float value = element.getAsFloat();
        return Float.isFinite(value) ? value : fallback;
    }

    private static final class Found {
        private FontExtents letters;
        private FontExtents symbols;

        private void addLetters(FontExtents extents) {
            letters = merge(letters, extents);
        }

        private void addSymbols(FontExtents extents) {
            symbols = merge(symbols, extents);
        }

        private static FontExtents merge(FontExtents current, FontExtents added) {
            if (current == null || added == null) {
                return current == null ? added : current;
            }
            return current.max(added);
        }
    }
}
