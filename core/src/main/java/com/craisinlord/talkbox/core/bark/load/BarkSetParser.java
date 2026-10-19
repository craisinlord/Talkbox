package com.craisinlord.talkbox.core.bark.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkAudience;
import com.craisinlord.talkbox.core.bark.BarkLine;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.BarkStyle;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.load.parse.StableKeys;
import com.craisinlord.talkbox.core.load.parse.TextParsing;
import com.craisinlord.talkbox.core.logic.Condition;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public final class BarkSetParser {
    public static final double MAX_COOLDOWN_SECONDS = 7 * 24 * 3600;
    public static final double MAX_DURATION_SECONDS = 30;
    public static final double MIN_DURATION_SECONDS = 0.5;
    public static final int MAX_BARKS = 256;
    public static final int MAX_LINES = 64;

    private static final String[] SET_FIELDS = {
        JsonFields.SCHEMA, FormatChain.FIELD, "speaker", "global_cooldown", "barks"
    };
    private static final String[] BARK_FIELDS = {
        "id", "trigger", "if", "priority", "weight", "lines", "cooldown", "once", "max_per_day", "audience",
        "duration", "actions", "interrupt", "style", "speaker"
    };
    private static final String[] LINE_FIELDS = {
        "id", TextParsing.TEXT, TextParsing.TRANSLATE, TextParsing.FALLBACK, TextParsing.VALUES, "mood", "voice", "weight", "if"
    };

    private final LogicReader logic;

    public BarkSetParser(LogicReader logic) {
        this.logic = logic;
    }

    public BarkSet parse(TbId id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, SET_FIELDS);
        JsonArray array = JsonFields.array(fields.require("barks"), fields.at("barks"));
        if (array.size() > MAX_BARKS) {
            throw fields.at("barks").fail("A bark set may hold at most " + MAX_BARKS + " barks");
        }
        List<Bark> barks = new ArrayList<>(array.size());
        List<String> unnamedKeys = StableKeys.assign(array, StableKeys::bark);
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = fields.at("barks").at(i);
            Bark bark = bark(array.get(i), unnamedKeys.get(i), at);
            if (!keys.add(bark.key())) {
                throw at.at("id").fail("Duplicate bark id '" + bark.key() + "'");
            }
            barks.add(bark);
        }
        BarkSet set = new BarkSet(
                id,
                fields.optInt(FormatChain.FIELD, FormatChain.FIRST_FORMAT),
                fields.optId("speaker"),
                seconds(fields, "global_cooldown", 0, MAX_COOLDOWN_SECONDS),
                barks);
        fields.finish();
        return set;
    }

    private Bark bark(JsonElement json, String unnamedKey, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, BARK_FIELDS);
        String key = Keys.keyOr(fields, StableKeys.FIELD, unnamedKey);
        List<BarkTriggerSpec> triggers = BarkTriggerParser.parseAll(fields.get("trigger"), fields.at("trigger"));
        Condition condition = fields.condition("if", logic);
        int weight = fields.optInt("weight", 1);
        if (weight < 0) {
            throw fields.at("weight").fail("Weight must be 0 or more");
        }
        List<BarkLine> lines = lines(fields.require("lines"), fields.at("lines"));
        int maxPerDay = fields.optInt("max_per_day", Bark.UNLIMITED_PER_DAY);
        if (maxPerDay < 0) {
            throw fields.at("max_per_day").fail("Must be 0 (unlimited) or more");
        }
        Bark bark = new Bark(
                key,
                triggers,
                condition,
                fields.optInt("priority", 0),
                weight,
                lines,
                seconds(fields, "cooldown", 0, MAX_COOLDOWN_SECONDS),
                fields.optBool("once", false),
                maxPerDay,
                audience(fields),
                duration(fields),
                fields.actions("actions", logic),
                fields.optBool("interrupt", false),
                style(fields),
                fields.optId("speaker"));
        fields.finish();
        return bark;
    }

    private List<BarkLine> lines(JsonElement json, ParseContext ctx) throws ContentException {
        List<BarkLine> lines = new ArrayList<>();
        List<String> unnamedKeys = StableKeys.assign(json, StableKeys::text);
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            if (array.isEmpty()) {
                throw ctx.fail("A bark needs at least one line");
            }
            if (array.size() > MAX_LINES) {
                throw ctx.fail("A bark may hold at most " + MAX_LINES + " lines");
            }
            Set<String> keys = new HashSet<>();
            for (int i = 0; i < array.size(); i++) {
                BarkLine line = line(array.get(i), unnamedKeys.get(i), ctx.at(i));
                if (!keys.add(line.key())) {
                    throw ctx.at(i).fail("Duplicate line id '" + line.key() + "'");
                }
                lines.add(line);
            }
        } else {
            lines.add(line(json, unnamedKeys.get(0), ctx.at(0)));
        }
        return lines;
    }

    private BarkLine line(JsonElement json, String unnamedKey, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(json)) {
            return new BarkLine(unnamedKey, TextSource.literal(json.getAsString()), null, null, 1, Condition.ALWAYS);
        }
        if (!json.isJsonObject()) {
            throw ctx.fail("A bark line must be a string or an object with \"text\" or \"translate\"");
        }
        ContentFields fields = ContentFields.of(json, ctx, LINE_FIELDS);
        String key = Keys.keyOr(fields, StableKeys.FIELD, unnamedKey);
        TextSource text = TextParsing.inline(fields);
        int weight = fields.optInt("weight", 1);
        if (weight < 0) {
            throw fields.at("weight").fail("Weight must be 0 or more");
        }
        BarkLine line = new BarkLine(key, text, fields.optString("mood"), fields.optId("voice"), weight, fields.condition("if", logic));
        fields.finish();
        return line;
    }

    private static BarkAudience audience(ContentFields fields) throws ContentException {
        if (!fields.has("audience")) {
            return BarkAudience.PLAYER;
        }
        JsonElement json = fields.get("audience");
        ParseContext at = fields.at("audience");
        if (JsonFields.isString(json)) {
            return audienceOf(json.getAsString(), BarkAudience.DEFAULT_NEARBY_RADIUS, at);
        }
        JsonObject obj = JsonFields.object(json, at);
        JsonFields.warnUnknown(obj, at, List.of("type", "radius"));
        double radius = JsonFields.optDouble(obj, "radius", BarkAudience.DEFAULT_NEARBY_RADIUS, at);
        if (!(radius > 0) || radius > BarkAudience.MAX_RADIUS) {
            throw at.at("radius").fail("Radius must be above 0 and at most " + (int) BarkAudience.MAX_RADIUS + " blocks");
        }
        BarkAudience audience = audienceOf(JsonFields.requireToken(obj, "type", at), radius, at.at("type"));
        if (audience.kind() == BarkAudience.Kind.PLAYER && JsonFields.has(obj, "radius")) {
            at.at("radius").warn("\"radius\" only applies to the \"nearby\" audience");
        }
        return audience;
    }

    private static BarkAudience audienceOf(String name, double radius, ParseContext ctx) throws ContentException {
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("player")) {
            return BarkAudience.PLAYER;
        }
        if (normalized.equals("nearby")) {
            return BarkAudience.nearby(radius);
        }
        throw ctx.fail("Unknown audience '" + name + "'; expected \"player\" or \"nearby\"");
    }

    private static int duration(ContentFields fields) throws ContentException {
        if (!fields.has("duration")) {
            return Bark.AUTO_DURATION;
        }
        JsonElement json = fields.get("duration");
        if (JsonFields.isString(json)) {
            if (json.getAsString().trim().equalsIgnoreCase("auto")) {
                return Bark.AUTO_DURATION;
            }
            throw fields.at("duration").fail("Expected \"auto\" or a number of seconds");
        }
        double value = JsonFields.asNumber(json, fields.at("duration"));
        if (value < MIN_DURATION_SECONDS || value > MAX_DURATION_SECONDS) {
            throw fields.at("duration").fail("Duration must be between " + MIN_DURATION_SECONDS + " and " + (int) MAX_DURATION_SECONDS + " seconds");
        }
        return BarkTriggerParser.seconds(value);
    }

    private static int style(ContentFields fields) throws ContentException {
        if (!fields.has("style")) {
            return BarkStyle.NONE;
        }
        JsonElement json = fields.get("style");
        ParseContext at = fields.at("style");
        int flags = 0;
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                flags |= styleFlag(JsonFields.asToken(array.get(i), at.at(i)), at.at(i));
            }
        } else {
            flags = styleFlag(JsonFields.asToken(json, at), at);
        }
        if (BarkStyle.has(flags, BarkStyle.SHOUT) && BarkStyle.has(flags, BarkStyle.WHISPER)) {
            at.warn("A bark cannot both shout and whisper; \"shout\" wins");
            flags &= ~BarkStyle.WHISPER;
        }
        return flags;
    }

    private static int styleFlag(String name, ParseContext ctx) throws ContentException {
        int flag = BarkStyle.byName(name);
        if (flag < 0) {
            throw ctx.fail("Unknown style '" + name + "'; expected one of " + new TreeSet<>(BarkStyle.NAMES.keySet()));
        }
        return flag;
    }

    private static int seconds(ContentFields fields, String key, double fallback, double max) throws ContentException {
        double value = fields.optDouble(key, fallback);
        if (value < 0 || value > max) {
            throw fields.at(key).fail("Must be between 0 and " + (long) max + " seconds");
        }
        return BarkTriggerParser.seconds(value);
    }
}
