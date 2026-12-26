package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.addon.AddonStep;
import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.load.AbilityParser;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Track;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.SkipRule;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class SequenceParser {
    public static final TbId NARRATOR = TbId.talkbox("narrator");
    public static final String PLAYER = "player";
    public static final String WORLD = "world";
    public static final String STRUCTURE = "structure";
    public static final String PIECE = "piece";
    public static final String SHIP = "ship";

    private final LogicReader logic;

    public SequenceParser(LogicReader logic) {
        this.logic = Objects.requireNonNull(logic, "logic");
    }

    public SequenceDefinition parse(TbId id, JsonObject json, ParseContext ctx) throws ContentException {
        JsonFields f = JsonFields.of(json, ctx, JsonFields.SCHEMA, FormatChain.FIELD, "skippable", "lock_player", "protect_player", "hide_hud",
                "letterbox", "participants", "tracks", "actors");
        SkipRule skip = skipRule(f);
        boolean lockPlayer = f.optBool("lock_player", true);
        boolean protectPlayer = f.optBool("protect_player", lockPlayer);
        boolean letterbox = false;
        double letterboxSize = SequenceDefinition.DEFAULT_LETTERBOX_SIZE;
        if (f.has("letterbox")) {
            JsonElement value = f.get("letterbox");
            if (value.isJsonObject()) {
                JsonFields lb = JsonFields.of(value, f.at("letterbox"), "enabled", "size");
                letterbox = lb.optBool("enabled", true);
                letterboxSize = lb.optDouble("size", letterboxSize);
                lb.finish();
            } else {
                letterbox = JsonFields.asBool(value, f.at("letterbox"));
            }
        }
        Map<String, TbId> participants = new LinkedHashMap<>();
        JsonObject cast = f.optObject("participants");
        if (cast != null) {
            for (Map.Entry<String, JsonElement> entry : cast.entrySet()) {
                ParseContext at = f.at("participants").at(entry.getKey());
                if (entry.getKey().equals(PLAYER) || entry.getKey().equals(WORLD) || entry.getKey().equals(STRUCTURE) || entry.getKey().equals(PIECE)) {
                    throw at.fail("\"" + entry.getKey() + "\" is reserved and cannot name a participant");
                }
                participants.put(entry.getKey(), JsonFields.parseId(JsonFields.asString(entry.getValue(), at), at));
            }
        }
        Map<String, SequenceActor> actors = new LinkedHashMap<>();
        JsonObject actorJson = f.optObject("actors");
        if (actorJson != null) {
            if (actorJson.size() > SequenceDefinition.MAX_ACTORS) {
                throw f.at("actors").fail("At most " + SequenceDefinition.MAX_ACTORS + " actors");
            }
            for (Map.Entry<String, JsonElement> entry : actorJson.entrySet()) {
                ParseContext at = f.at("actors").at(entry.getKey());
                String alias = entry.getKey();
                if (alias.equals(PLAYER) || alias.equals(WORLD) || alias.equals(STRUCTURE) || alias.equals(PIECE)) {
                    throw at.fail("\"" + alias + "\" is reserved and cannot name an actor");
                }
                if (participants.containsKey(alias)) {
                    throw at.fail("'" + alias + "' is already a participant; an actor is a participant the sequence brings in, so list it once");
                }
                SequenceActor actor = actor(alias, entry.getValue(), at);
                actors.put(alias, actor);
                participants.put(alias, actor.npc());
            }
        }
        JsonObject trackJson = JsonFields.object(f.require("tracks"), f.at("tracks"));
        List<Track> tracks = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : trackJson.entrySet()) {
            ParseContext at = f.at("tracks").at(entry.getKey());
            JsonArray array = JsonFields.array(entry.getValue(), at);
            List<Step> steps = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                steps.add(step(array.get(i), at.at(i)));
            }
            tracks.add(new Track(entry.getKey(), steps));
        }
        if (tracks.isEmpty()) {
            throw f.at("tracks").fail("A sequence needs at least one track");
        }
        f.finish();
        return new SequenceDefinition(id, skip, lockPlayer, f.optBool("hide_hud", false), letterbox, letterboxSize,
                participants, tracks, actors, protectPlayer);
    }

    private SequenceActor actor(String alias, JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields f = JsonFields.of(json, ctx, "npc", "template", "at", "seat", "look_at", "if", "arrive", "leave", "pose",
                AbilityParser.MOUNT);
        if (f.has("npc") == f.has("template")) {
            throw ctx.fail("An actor needs exactly one of \"npc\" (the real character, stood in) or \"template\" (a fresh copy)");
        }
        SequenceActor.Kind kind = f.has("npc") ? SequenceActor.Kind.NPC : SequenceActor.Kind.TEMPLATE;
        String key = kind.key();
        TbId npc = JsonFields.parseId(f.requireString(key), f.at(key));
        if (f.has("at") == f.has("seat")) {
            throw ctx.fail("An actor needs exactly one of \"at\" (where it stands) or \"seat\" (where it sits)");
        }
        boolean seated = f.has("seat");
        String placeKey = seated ? "seat" : "at";
        Anchor at = anchor(f.require(placeKey), f.at(placeKey), false);
        String pose = f.has("pose") ? ScenePose.read(f, "pose") : null;
        if (seated && pose != null && !ScenePose.SIT.equals(pose)) {
            throw f.at("pose").fail("An actor on a \"seat\" sits; leave out \"pose\" or use \"sit\"");
        }
        Anchor lookAt = f.has("look_at") ? anchor(f.get("look_at"), f.at("look_at"), true) : null;
        if (at.kind() == Anchor.Kind.PARTICIPANT && at.participant().equals(alias) || lookAt != null && lookAt.kind() == Anchor.Kind.PARTICIPANT
                && lookAt.participant().equals(alias)) {
            throw ctx.fail("An actor cannot be placed or turned relative to itself");
        }
        Condition when = f.has("if") ? logic.condition(f.get("if"), f.at("if")) : null;
        String arriveName = f.optString("arrive", SequenceActor.Arrival.INSTANT.key());
        SequenceActor.Arrival arrive = SequenceEnums.byKey(SequenceActor.Arrival.class, arriveName)
                .orElseThrow(() -> f.at("arrive").fail("Expected \"instant\", \"portal\" or \"waystone\""));
        SequenceActor.Arrival leave = null;
        if (f.has("leave")) {
            String leaveName = f.requireString("leave");
            leave = SequenceEnums.byKey(SequenceActor.Arrival.class, leaveName)
                    .orElseThrow(() -> f.at("leave").fail("Expected \"instant\", \"portal\" or \"waystone\""));
        }
        MountSpec mount = f.has(AbilityParser.MOUNT) ? AbilityParser.mount(f.get(AbilityParser.MOUNT), f.at(AbilityParser.MOUNT)) : null;
        if (mount != null && seated) {
            throw f.at(AbilityParser.MOUNT).fail("An actor either sits on a \"seat\" or rides a \"mount\", not both");
        }
        if (mount != null && pose != null) {
            f.at("pose").warn("A mounted actor rides; its \"pose\" is shown once it dismounts");
        }
        if ((arrive == SequenceActor.Arrival.WAYSTONE || leave == SequenceActor.Arrival.WAYSTONE)
                && !AbilityIntegrations.active(AbilityIntegrations.WAYSTONES)) {
            f.ctx().info("Waystones is not active, so the waystone arrival is drawn without a waystone to step out of");
        }
        f.finish();
        return new SequenceActor(alias, kind, npc, at, lookAt, when, arrive, pose, seated, leave, mount);
    }

    private static SkipRule skipRule(JsonFields f) throws ContentException {
        if (!f.has("skippable")) {
            return SkipRule.ALWAYS;
        }
        JsonElement value = f.get("skippable");
        if (JsonFields.isString(value)) {
            if (value.getAsString().equals("after_seen")) {
                return SkipRule.AFTER_SEEN;
            }
            throw f.at("skippable").fail("Expected true, false or \"after_seen\"");
        }
        return JsonFields.asBool(value, f.at("skippable")) ? SkipRule.ALWAYS : SkipRule.NEVER;
    }

    private Step step(JsonElement element, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(element, ctx);
        String type = JsonFields.requireToken(obj, "type", ctx);
        Optional<TbId> addon = AddonTypes.idOf(type);
        if (addon.isPresent()) {
            return new Step(JsonFields.has(obj, "at") ? JsonFields.asNumber(obj.get("at"), ctx.at("at")) : null,
                    JsonFields.optBool(obj, "async", false, ctx), AddonStep.parse(addon.get(), obj, ctx));
        }
        StepType stepType = StepType.byKey(type).orElse(null);
        if (stepType == null) {
            String suggestion = Suggestions.closest(type, StepType.KEYS);
            throw ctx.at("type").fail("Unknown step type '" + type + "'" + (suggestion == null ? "" : " (did you mean '" + suggestion + "'?)"));
        }
        JsonFields f = stepType.fields(obj, ctx);
        StepAction action = stepType.parse(f, logic);
        Double at = f.has("at") ? JsonFields.asNumber(f.get("at"), f.at("at")) : null;
        boolean async = f.optBool("async", false);
        f.finish();
        return new Step(at, async, action);
    }

    public static double autoDuration(String markup, String translateKey) {
        if (markup == null || markup.isEmpty()) {
            return translateKey == null ? 2.0 : 3.0;
        }
        int length = MarkupParser.lenient().parse(markup).text().length();
        return Math.max(2.0, 1.0 + 0.06 * length);
    }

    static String written(TextSource source) {
        if (source instanceof TextSource.Translated translated) {
            return translated.fallback() == null ? "" : translated.fallback();
        }
        return source.localized().text();
    }

    public static String participant(JsonElement value, ParseContext ctx) throws ContentException {
        String alias = JsonFields.asToken(value, ctx);
        if (alias.equals(PLAYER) || alias.equals(WORLD) || alias.equals(STRUCTURE) || alias.equals(PIECE)) {
            throw ctx.fail("\"" + alias + "\" is not an NPC participant");
        }
        return alias;
    }

    public static int parseColor(JsonElement value, ParseContext ctx) throws ContentException {
        if (JsonFields.isNumber(value)) {
            return (int) JsonFields.asLong(value, ctx);
        }
        String text = JsonFields.asToken(value, ctx).toLowerCase(Locale.ROOT);
        if (text.equals("black")) {
            return 0xFF000000;
        }
        if (text.equals("white")) {
            return 0xFFFFFFFF;
        }
        if (text.startsWith("#") && (text.length() == 7 || text.length() == 9)) {
            try {
                long parsed = Long.parseLong(text.substring(1), 16);
                return text.length() == 7 ? (int) (0xFF000000L | parsed) : (int) parsed;
            } catch (NumberFormatException e) {
                throw ctx.fail("Invalid color '" + text + "'");
            }
        }
        throw ctx.fail("Expected a color like \"#RRGGBB\", \"#AARRGGBB\", \"black\" or \"white\"");
    }

    public static Vec3 vec(JsonElement value, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(value, ctx);
        if (array.size() != 3) {
            throw ctx.fail("Expected [x, y, z]");
        }
        return new Vec3(JsonFields.asNumber(array.get(0), ctx.at(0)), JsonFields.asNumber(array.get(1), ctx.at(1)),
                JsonFields.asNumber(array.get(2), ctx.at(2)));
    }

    public static Anchor anchor(JsonElement value, ParseContext ctx, boolean eyeDefault) throws ContentException {
        Vec3 eye = eyeDefault ? new Vec3(0, Anchor.EYE_HEIGHT, 0) : Vec3.ZERO;
        if (value != null && value.isJsonArray()) {
            return Anchor.world(vec(value, ctx));
        }
        if (JsonFields.isString(value)) {
            return relative(JsonFields.asToken(value, ctx), eye, ctx);
        }
        JsonFields f = JsonFields.of(value, ctx, "relative_to", "offset", "structure", "scale", PIECE, SHIP);
        String relative = f.optString("relative_to", WORLD).trim();
        Vec3 offset = f.has("offset") ? vec(f.get("offset"), f.at("offset")) : Vec3.ZERO;
        if (f.has(SHIP)) {
            if (!relative.equals(SHIP)) {
                throw f.at(SHIP).fail("A ship frame needs \"relative_to\": \"ship\" and the ship's name in \"ship\"");
            }
            String ship = f.requireString(SHIP).trim();
            if (ship.isEmpty()) {
                throw f.at(SHIP).fail("\"ship\" needs a ship name");
            }
            if (f.has("structure") || f.has("scale") || f.has(PIECE)) {
                throw f.at(SHIP).fail("A ship frame takes only \"ship\" and \"offset\"");
            }
            f.finish();
            return Anchor.ship(ship, offset);
        }
        if (relative.equals(PIECE)) {
            if (f.has("structure")) {
                throw f.at("structure").fail("\"structure\" only applies with \"relative_to\": \"structure\"; a piece is found by its template with \"piece\"");
            }
            String piece = f.has(PIECE) ? pieceSelector(f.optString(PIECE, "").trim(), f.at(PIECE)) : null;
            Anchor.Scale scale = SequenceEnums.byKey(Anchor.Scale.class, f.optString("scale", "blocks").trim())
                    .orElseThrow(() -> f.at("scale").fail("Expected \"blocks\", \"size\" or \"footprint\""));
            f.finish();
            return Anchor.piece(piece, offset, scale);
        }
        if (f.has(PIECE)) {
            throw f.at(PIECE).fail("\"piece\" only applies with \"relative_to\": \"piece\"");
        }
        if (relative.equals(STRUCTURE)) {
            String selector = f.has("structure") ? structureSelector(f.optString("structure", "").trim(), f.at("structure")) : null;
            Anchor.Scale scale = SequenceEnums.byKey(Anchor.Scale.class, f.optString("scale", "blocks").trim())
                    .orElseThrow(() -> f.at("scale").fail("Expected \"blocks\", \"size\" or \"footprint\""));
            f.finish();
            return Anchor.structure(selector, offset, scale);
        }
        if (f.has("structure")) {
            throw f.at("structure").fail("\"structure\" only applies with \"relative_to\": \"structure\"");
        }
        if (f.has("scale")) {
            throw f.at("scale").fail("\"scale\" only applies with \"relative_to\": \"structure\" or \"piece\"");
        }
        f.finish();
        return relative(relative, offset, ctx);
    }

    private static String pieceSelector(String value, ParseContext ctx) throws ContentException {
        try {
            PieceMatcher.parse(value);
        } catch (IllegalArgumentException e) {
            throw ctx.fail("Invalid piece: " + e.getMessage() + " (use a template id or a prefix ending in *)");
        }
        return value;
    }

    private static String structureSelector(String value, ParseContext ctx) throws ContentException {
        String id = value.startsWith("#") ? value.substring(1) : value;
        if (id.isEmpty()) {
            throw ctx.fail("Expected a structure id or #tag");
        }
        JsonFields.parseId(id, ctx);
        return value;
    }

    private static Anchor relative(String name, Vec3 offset, ParseContext ctx) throws ContentException {
        if (name.equals(WORLD)) {
            return Anchor.world(offset);
        }
        if (name.equals(PLAYER)) {
            return Anchor.player(offset);
        }
        if (name.equals(STRUCTURE)) {
            return Anchor.structure(null, offset, Anchor.Scale.BLOCKS);
        }
        if (name.equals(PIECE)) {
            return Anchor.piece(null, offset, Anchor.Scale.BLOCKS);
        }
        if (name.isEmpty()) {
            throw ctx.fail("Expected \"world\", \"player\", \"structure\", \"piece\" or a participant name");
        }
        return Anchor.participant(name, offset);
    }
}
