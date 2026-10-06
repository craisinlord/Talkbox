package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.style.LayeredPanel.Anchor;
import com.craisinlord.talkbox.core.style.LayeredPanel.Corners;
import com.craisinlord.talkbox.core.style.LayeredPanel.Edges;
import com.craisinlord.talkbox.core.style.LayeredPanel.Fill;
import com.craisinlord.talkbox.core.style.LayeredPanel.Picture;
import com.craisinlord.talkbox.core.style.LayeredPanel.Shadow;
import com.craisinlord.talkbox.core.style.LayeredPanel.Side;
import com.craisinlord.talkbox.core.style.LayeredPanel.Slices;
import com.craisinlord.talkbox.core.style.LayeredPanel.Source;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class LayeredPanelParser {
    static final String LAYERS = "layers";
    static final String TEXTURE = "texture";
    static final String TEXTURE_SIZE = "texture_size";

    private static final String TYPE = "type";
    private static final String COLOR = "color";
    private static final String REGION = "region";
    private static final String INSET = "inset";
    private static final String SIZE = "size";
    private static final String SIDE = "side";
    private static final String SLICE = "slice";
    private static final String POSITION = "position";
    private static final String ANCHOR = "anchor";
    private static final String FLIP = "flip";
    private static final String SHADOW = "shadow";
    private static final String TURN = "turn";
    private static final int DEFAULT_SIZE = 16;
    private static final int MAX_SIZE = 8192;
    private static final int MAX_OFFSET = 64;

    private static final Map<String, LayerType> TYPES = new LinkedHashMap<>();

    static {
        TYPES.put("fill", new LayerType(plain(INSET, SIDE, SIZE), textured(REGION, INSET, SIDE, SIZE), LayeredPanelParser::fill));
        TYPES.put("edges", new LayerType(plain(INSET, SIZE), textured(REGION, INSET, SIZE, TURN), LayeredPanelParser::edges));
        TYPES.put("corners", new LayerType(plain(INSET, SIZE), textured(REGION, INSET), LayeredPanelParser::corners));
        TYPES.put("picture", new LayerType(plain(POSITION, ANCHOR), textured(REGION, POSITION, ANCHOR, FLIP, SHADOW), LayeredPanelParser::picture));
        TYPES.put("nine_slice", new LayerType(plain(INSET, SLICE), textured(INSET, SLICE), LayeredPanelParser::slices));
    }

    private static final Set<String> KEYS = allKeys();

    private LayeredPanelParser() {}

    private interface LayerBuilder {
        PanelLayer build(JsonObject json, ParseContext ctx, Source source, boolean plain) throws ContentException;
    }

    private record LayerType(Set<String> plainKeys, Set<String> texturedKeys, LayerBuilder builder) {
        Set<String> keys(boolean plain) {
            return plain ? plainKeys : texturedKeys;
        }
    }

    private static Set<String> plain(String... own) {
        return join(List.of(TYPE, COLOR), own);
    }

    private static Set<String> textured(String... own) {
        return join(List.of(TYPE, TEXTURE, TEXTURE_SIZE, "frames", "tint"), own);
    }

    private static Set<String> join(List<String> common, String... own) {
        Set<String> keys = new LinkedHashSet<>(common);
        keys.addAll(List.of(own));
        return keys;
    }

    private static Set<String> allKeys() {
        Set<String> keys = new LinkedHashSet<>();
        for (LayerType type : TYPES.values()) {
            keys.addAll(type.plainKeys());
            keys.addAll(type.texturedKeys());
        }
        return keys;
    }

    static Set<String> typeNames() {
        return Set.copyOf(TYPES.keySet());
    }

    static Set<String> keys() {
        return Set.copyOf(KEYS);
    }

    static LayeredPanel parse(JsonObject json, ParseContext ctx, Insets slices, PanelScope scope) throws ContentException {
        JsonElement element = json.get(LAYERS);
        ParseContext layersCtx = ctx.at(LAYERS);
        if (!element.isJsonArray() || element.getAsJsonArray().size() == 0
                || element.getAsJsonArray().size() > LayeredPanel.MAX_LAYERS) {
            throw layersCtx.fail("Expected a list of 1 to " + LayeredPanel.MAX_LAYERS + " layers");
        }
        JsonArray array = element.getAsJsonArray();
        List<PanelLayer> layers = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext layerCtx = layersCtx.at(i);
            JsonObject layer = StyleJson.object(array.get(i), layerCtx);
            try {
                PanelLayer built = layer(layer, layerCtx, scope);
                if (built instanceof Picture picture && StyleJson.bool(layer, SHADOW, layerCtx, false)) {
                    layers.add(new Shadow(picture));
                }
                layers.add(built);
            } catch (IllegalArgumentException e) {
                throw layerCtx.fail(e.getMessage());
            }
        }
        return new LayeredPanel(slices, layers);
    }

    private static PanelLayer layer(JsonObject json, ParseContext ctx, PanelScope scope) throws ContentException {
        StyleJson.warnUnknownKeys(json, ctx, KEYS);
        String name = typeName(json, ctx);
        LayerType type = TYPES.get(name);
        boolean plain = json.has(COLOR);
        Set<String> used = type.keys(plain);
        for (String key : json.keySet()) {
            if (KEYS.contains(key) && !used.contains(key)) {
                ctx.at(key).warn("\"" + key + "\" does nothing in a " + name + " layer with a " + (plain ? COLOR : TEXTURE));
            }
        }
        return type.builder().build(json, ctx, source(json, ctx, scope), plain);
    }

    private static String typeName(JsonObject json, ParseContext ctx) throws ContentException {
        JsonElement element = json.get(TYPE);
        String allowed = String.join(", ", TYPES.keySet());
        if (element == null || element.isJsonNull()) {
            throw ctx.at(TYPE).fail("Missing \"type\", expected one of [" + allowed + "]");
        }
        String name = StyleJson.isString(element) ? element.getAsString().trim().toLowerCase(Locale.ROOT) : "";
        if (!TYPES.containsKey(name)) {
            throw ctx.at(TYPE).fail("Expected one of [" + allowed + "] but got " + element);
        }
        return name;
    }

    private static PanelLayer fill(JsonObject json, ParseContext ctx, Source source, boolean plain) throws ContentException {
        Side side = StyleJson.enumValue(json, SIDE, ctx, Side.ALL, Side.class);
        int size = size(json, ctx);
        switch (side) {
            case ALL -> {
                if (json.has(SIZE)) {
                    ctx.at(SIZE).warn("\"size\" does nothing in a fill layer without a \"side\"");
                }
                TinyTiles.warnArea(source.width(), source.height(), ctx);
            }
            case TOP, BOTTOM -> TinyTiles.warnStrip(source.width(), source.height() < size ? source.height() : 1, ctx);
            case LEFT, RIGHT -> TinyTiles.warnStrip(source.width() < size ? source.width() : 1, source.height(), ctx);
        }
        return new Fill(source, inset(json, ctx), side, size);
    }

    private static PanelLayer edges(JsonObject json, ParseContext ctx, Source source, boolean plain) throws ContentException {
        boolean turn = StyleJson.bool(json, TURN, ctx, true);
        if (turn) {
            if (!plain && json.has(SIZE)) {
                ctx.at(SIZE).warn("\"size\" does nothing in an edges layer whose texture is turned");
            }
            TinyTiles.warnStrip(1, source.height(), ctx);
            return new Edges(source, inset(json, ctx), plain ? size(json, ctx) : source.width(), true);
        }
        TinyTiles.warnStrip(source.width(), source.height(), ctx);
        return new Edges(source, inset(json, ctx), size(json, ctx), false);
    }

    private static PanelLayer corners(JsonObject json, ParseContext ctx, Source source, boolean plain) throws ContentException {
        int width = plain ? size(json, ctx) : source.width();
        int height = plain ? width : source.height();
        return new Corners(source, inset(json, ctx), width, height);
    }

    private static PanelLayer picture(JsonObject json, ParseContext ctx, Source source, boolean plain) throws ContentException {
        int[] position = pair(json, POSITION, ctx, new int[] {0, 0}, -MAX_OFFSET, "Expected [x, y]");
        Anchor anchor = StyleJson.enumValue(json, ANCHOR, ctx, Anchor.TOP_LEFT, Anchor.class);
        return new Picture(source, anchor, position[0], position[1], StyleJson.bool(json, FLIP, ctx, false));
    }

    private static PanelLayer slices(JsonObject json, ParseContext ctx, Source source, boolean plain) throws ContentException {
        Insets insets = StyleJson.insets(json, SLICE, ctx, Insets.ZERO);
        TinyTiles.warnArea(source.textureWidth() - insets.horizontal(), source.textureHeight() - insets.vertical(), ctx);
        return new Slices(source, inset(json, ctx), insets);
    }

    private static int inset(JsonObject json, ParseContext ctx) throws ContentException {
        return StyleJson.integer(json, INSET, ctx, 0, -MAX_OFFSET, MAX_SIZE);
    }

    private static int size(JsonObject json, ParseContext ctx) throws ContentException {
        return StyleJson.integer(json, SIZE, ctx, 1, 1, MAX_SIZE);
    }

    private static Source source(JsonObject json, ParseContext ctx, PanelScope scope) throws ContentException {
        if (json.has(COLOR)) {
            return Source.color(scope.color(json, COLOR, ctx));
        }
        TextureRef texture = TextureRef.parse(json, TEXTURE, ctx, null);
        if (texture == null) {
            throw ctx.at(TEXTURE).fail("A layer needs a \"texture\" or a \"color\"");
        }
        int[] size = textureSize(json, ctx, DEFAULT_SIZE, DEFAULT_SIZE);
        int[] region = {0, 0, size[0], size[1]};
        JsonElement element = json.get(REGION);
        if (element != null && !element.isJsonNull()) {
            ParseContext regionCtx = ctx.at(REGION);
            if (!element.isJsonArray() || element.getAsJsonArray().size() != region.length) {
                throw regionCtx.fail("Expected [x, y, width, height]");
            }
            for (int i = 0; i < region.length; i++) {
                region[i] = StyleJson.integerValue(element.getAsJsonArray().get(i), regionCtx.at(i), i < 2 ? 0 : 1, MAX_SIZE);
            }
        }
        return new Source(scope.texture(texture), size[0], size[1], StyleJson.bool(json, "frames", ctx, false), region[0], region[1],
                region[2], region[3], scope.color(json, "tint", ctx));
    }

    static int[] textureSize(JsonObject json, ParseContext ctx, int width, int height) throws ContentException {
        JsonElement size = json.get(TEXTURE_SIZE);
        if (size != null && size.isJsonPrimitive()) {
            int both = StyleJson.integerValue(size, ctx.at(TEXTURE_SIZE), 1, MAX_SIZE);
            return new int[] {both, both};
        }
        return pair(json, TEXTURE_SIZE, ctx, new int[] {width, height}, 1, "Expected a size number or [width, height]");
    }

    private static int[] pair(JsonObject json, String key, ParseContext ctx, int[] fallback, int min, String expected)
            throws ContentException {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        ParseContext pairCtx = ctx.at(key);
        if (!element.isJsonArray() || element.getAsJsonArray().size() != 2) {
            throw pairCtx.fail(expected);
        }
        JsonArray array = element.getAsJsonArray();
        return new int[] {StyleJson.integerValue(array.get(0), pairCtx.at(0), min, MAX_SIZE),
            StyleJson.integerValue(array.get(1), pairCtx.at(1), min, MAX_SIZE)};
    }
}
