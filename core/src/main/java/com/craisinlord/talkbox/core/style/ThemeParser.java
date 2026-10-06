package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.style.ThemeDefinition.ChoiceColors;
import com.craisinlord.talkbox.core.style.ThemeDefinition.ContinueIndicator;
import com.craisinlord.talkbox.core.style.ThemeDefinition.IndicatorAnimation;
import com.craisinlord.talkbox.core.style.ThemeDefinition.PortraitPlacement;
import com.craisinlord.talkbox.core.style.ThemeDefinition.Transition;
import com.craisinlord.talkbox.core.style.ThemeDefinition.TransitionKind;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Set;

public final class ThemeParser {
    private static final String INDICATOR = "continue_indicator";
    private static final String DECORATION = "decoration";
    private static final String NO_DECORATION = "none";
    private static final String ROOM = "room";
    private static final String MIN_WIDTH = "min_width";
    private static final int MAX_ROOM = 512;
    private static final Set<String> LAYERED_KEYS = Set.of("slice", LayeredPanelParser.LAYERS);

    public static final String PARENT = "parent";
    public static final String ABSTRACT = "abstract";

    static final Set<String> TOP_LEVEL_KEYS = Set.of(
            StyleJson.SCHEMA, StyleJson.FORMAT, PARENT, ABSTRACT, "box", "name_plate", "padding", "text_color", "name_color",
            "choice_colors", INDICATOR, "box_opacity", "open_animation", "close_animation", "portrait", "max_text_width",
            "palette", DECORATION, TextureNames.TEXTURES, ThemeRequirements.REQUIRES);

    static final Set<String> DECORATION_KEYS = Set.of(LayeredPanelParser.LAYERS, ROOM, MIN_WIDTH);

    private ThemeParser() {}

    public static TbId parentOf(JsonObject json, ParseContext ctx) throws ContentException {
        return StyleJson.id(json, PARENT, ctx, null);
    }

    public static ThemeDefinition parse(TbId id, JsonObject json, ParseContext ctx, ThemeDefinition base)
            throws ContentException {
        return parse(id, json, ctx, ParsedTheme.of(base)).definition();
    }

    static ParsedTheme parse(TbId id, JsonObject json, ParseContext ctx, ParsedTheme inherited) throws ContentException {
        StyleJson.requireFormat(json, ctx, ThemeDefinition.CURRENT_FORMAT);
        StyleJson.warnUnknownKeys(json, ctx, TOP_LEVEL_KEYS);
        ThemeDefinition base = inherited.definition();
        TbId parent = parentOf(json, ctx);
        boolean isAbstract = StyleJson.bool(json, ABSTRACT, ctx, false);
        Palette palette = StyleJson.palette(json, "palette", ctx, base.palette());
        ColorResolver colors = new ColorResolver(Palette.EMPTY, palette);
        TextureNames ownTextures = TextureNames.parse(json, ctx);
        ThemeRequirements.check(json, ownTextures, ctx);
        TextureNames textures = inherited.textures().overlay(ownTextures);
        checkTextures(textures, isAbstract, ctx);
        PanelScope scope = new PanelScope(colors, textures, isAbstract);
        PanelSpec box = panel(json, "box", ctx, inherited.box(), ThemeDefinition.FALLBACK.box());
        PanelSpec namePlate = panel(json, "name_plate", ctx, inherited.namePlate(), ThemeDefinition.FALLBACK.namePlate());
        PanelSpec indicator = indicator(json, ctx, inherited.indicator());
        PanelSpec decoration = decoration(json, ctx, inherited.decoration());
        try {
            return new ParsedTheme(new ThemeDefinition(
                    id,
                    parent,
                    resolve(box, inherited.box(), "box", ctx, scope),
                    resolve(namePlate, inherited.namePlate(), "name_plate", ctx, scope),
                    StyleJson.insets(json, "padding", ctx, base.padding()),
                    StyleJson.color(json, "text_color", ctx, base.textColor(), colors),
                    StyleJson.color(json, "name_color", ctx, base.nameColor(), colors),
                    choiceColors(json, ctx, base.choiceColors(), colors),
                    continueIndicator(json, ctx, base.continueIndicator(),
                            resolve(indicator, inherited.indicator(), INDICATOR, ctx, scope)),
                    StyleJson.number(json, "box_opacity", ctx, base.boxOpacity(), 0f, 1f),
                    transition(json, "open_animation", ctx, base.openAnimation()),
                    transition(json, "close_animation", ctx, base.closeAnimation()),
                    StyleJson.enumValue(json, "portrait", ctx, base.portraitPlacement(), PortraitPlacement.class),
                    StyleJson.integer(json, "max_text_width", ctx, base.maxTextWidth(), 1, 8192),
                    palette,
                    themeDecoration(json, ctx, base.decoration(), resolve(decoration, inherited.decoration(), DECORATION, ctx, scope))),
                    textures, box, namePlate, indicator, decoration, isAbstract);
        } catch (IllegalArgumentException e) {
            throw ctx.fail(e.getMessage());
        }
    }

    private static Panel resolve(PanelSpec spec, PanelSpec inherited, String key, ParseContext ctx, PanelScope scope)
            throws ContentException {
        try {
            return spec.resolve(scope, spec == inherited ? new ContentProblems() : ctx.problems());
        } catch (ContentException e) {
            throw explain(e, ctx, ctx.at(key));
        }
    }

    private static void checkTextures(TextureNames textures, boolean open, ParseContext ctx) throws ContentException {
        try {
            textures.check(open);
        } catch (ContentException e) {
            throw explain(e, ctx, ctx.at(TextureNames.TEXTURES));
        }
    }

    private static ContentException explain(ContentException e, ParseContext own, ParseContext where) {
        boolean inOwnFile = e.location().startsWith(own.describe() + " ");
        return inOwnFile ? e : where.fail(e.rawMessage() + " (used by " + e.location() + ")");
    }

    private static PanelSpec panel(JsonObject json, String key, ParseContext ctx, PanelSpec base, Panel fallback) throws ContentException {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return base;
        }
        ParseContext panelCtx = ctx.at(key);
        if (element.isJsonObject() && element.getAsJsonObject().has(LayeredPanelParser.LAYERS)) {
            JsonObject layered = element.getAsJsonObject();
            StyleJson.warnUnknownKeys(layered, panelCtx, LAYERED_KEYS);
            return new PanelSpec.Layered(layered, StyleJson.insets(layered, "slice", panelCtx, base.slices()), panelCtx);
        }
        return nineSlice(element, panelCtx, (PanelSpec.Sliced) (base instanceof PanelSpec.Sliced ? base : PanelSpec.of(fallback)));
    }

    private static PanelSpec.Sliced nineSlice(JsonElement element, ParseContext sliceCtx, PanelSpec.Sliced base) throws ContentException {
        if (StyleJson.isString(element)) {
            return new PanelSpec.Sliced(TextureRef.parse(element, sliceCtx), base.slices(), base.width(), base.height());
        }
        JsonObject slice = StyleJson.object(element, sliceCtx);
        TextureRef texture = TextureRef.parse(slice, LayeredPanelParser.TEXTURE, sliceCtx, base.texture());
        Insets insets = StyleJson.insets(slice, "slice", sliceCtx, base.slices());
        int[] size = LayeredPanelParser.textureSize(slice, sliceCtx, base.width(), base.height());
        int width = size[0];
        int height = size[1];
        if (insets.horizontal() > width || insets.vertical() > height) {
            throw sliceCtx.at("slice").fail("Slice insets exceed the texture size " + width + "x" + height);
        }
        TinyTiles.warnArea(width - insets.horizontal(), height - insets.vertical(), sliceCtx);
        return new PanelSpec.Sliced(texture, insets, width, height);
    }

    private static ChoiceColors choiceColors(JsonObject json, ParseContext ctx, ChoiceColors base,
            ColorResolver colors) throws ContentException {
        JsonObject choice = StyleJson.optionalObject(json, "choice_colors", ctx);
        if (choice == null) {
            return base;
        }
        ParseContext choiceCtx = ctx.at("choice_colors");
        return new ChoiceColors(
                StyleJson.color(choice, "normal", choiceCtx, base.normal(), colors),
                StyleJson.color(choice, "hover", choiceCtx, base.hover(), colors),
                StyleJson.color(choice, "locked", choiceCtx, base.locked(), colors),
                StyleJson.color(choice, "dimmed", choiceCtx, base.dimmed(), colors));
    }

    private static ContinueIndicator continueIndicator(JsonObject json, ParseContext ctx, ContinueIndicator base, Panel picture)
            throws ContentException {
        JsonObject indicator = StyleJson.optionalObject(json, INDICATOR, ctx);
        if (indicator == null) {
            return new ContinueIndicator(picture, base.animation(), base.periodMs());
        }
        ParseContext indicatorCtx = ctx.at(INDICATOR);
        return new ContinueIndicator(
                picture,
                StyleJson.enumValue(indicator, "animation", indicatorCtx, base.animation(), IndicatorAnimation.class),
                StyleJson.integer(indicator, "period_ms", indicatorCtx, base.periodMs(), 1, 60_000));
    }

    private static PanelSpec indicator(JsonObject json, ParseContext ctx, PanelSpec base) throws ContentException {
        JsonObject indicator = StyleJson.optionalObject(json, INDICATOR, ctx);
        if (indicator == null) {
            return base;
        }
        ParseContext indicatorCtx = ctx.at(INDICATOR);
        if (indicator.has(LayeredPanelParser.LAYERS)) {
            return new PanelSpec.Layered(indicator, Insets.ZERO, indicatorCtx);
        }
        TextureRef texture = TextureRef.parse(indicator, LayeredPanelParser.TEXTURE, indicatorCtx, null);
        return texture == null ? base : new PanelSpec.Sliced(texture, Insets.ZERO, ContinueIndicator.SIZE, ContinueIndicator.SIZE);
    }

    private static PanelSpec decoration(JsonObject json, ParseContext ctx, PanelSpec base) throws ContentException {
        JsonElement element = json.get(DECORATION);
        if (element == null || element.isJsonNull()) {
            return base;
        }
        ParseContext decorationCtx = ctx.at(DECORATION);
        if (StyleJson.isString(element)) {
            if (!element.getAsString().trim().equals(NO_DECORATION)) {
                throw decorationCtx.fail("Expected \"" + NO_DECORATION + "\" or an object with \"" + LayeredPanelParser.LAYERS + "\"");
            }
            return PanelSpec.of(ThemeDecoration.NONE.picture());
        }
        JsonObject decoration = StyleJson.object(element, decorationCtx);
        StyleJson.warnUnknownKeys(decoration, decorationCtx, DECORATION_KEYS);
        return decoration.has(LayeredPanelParser.LAYERS) ? new PanelSpec.Layered(decoration, Insets.ZERO, decorationCtx) : base;
    }

    private static ThemeDecoration themeDecoration(JsonObject json, ParseContext ctx, ThemeDecoration base, Panel picture)
            throws ContentException {
        if (picture.layers().isEmpty()) {
            return ThemeDecoration.NONE;
        }
        JsonObject decoration = StyleJson.optionalObject(json, DECORATION, ctx);
        if (decoration == null) {
            return new ThemeDecoration(picture, base.room(), base.minWidth());
        }
        ParseContext decorationCtx = ctx.at(DECORATION);
        return new ThemeDecoration(picture,
                StyleJson.integer(decoration, ROOM, decorationCtx, base.room(), 0, MAX_ROOM),
                StyleJson.integer(decoration, MIN_WIDTH, decorationCtx, base.minWidth(), 1, 8192));
    }

    private static Transition transition(JsonObject json, String key, ParseContext ctx, Transition base)
            throws ContentException {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) {
            return base;
        }
        ParseContext transitionCtx = ctx.at(key);
        if (StyleJson.isString(element)) {
            return new Transition(StyleJson.enumOf(element, transitionCtx, TransitionKind.class), base.durationMs());
        }
        JsonObject transition = StyleJson.object(element, transitionCtx);
        return new Transition(
                StyleJson.enumValue(transition, "type", transitionCtx, base.kind(), TransitionKind.class),
                StyleJson.integer(transition, "duration_ms", transitionCtx, base.durationMs(), 0, 60_000));
    }
}
