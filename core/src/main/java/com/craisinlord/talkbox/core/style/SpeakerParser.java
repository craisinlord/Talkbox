package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SpeakerParser {
    private static final String LIVE = "live";
    private static final String FACE = "face";
    static final Set<String> TOP_LEVEL_KEYS = Set.of(
            StyleJson.SCHEMA, StyleJson.FORMAT, "display_name", "name_color", "font", "voice", "text_speed", "theme", "box_style",
            "portraits", "palette");
    static final Set<String> VOICE_KEYS = Set.of(
            "sound", "sounds", "pitch", "variance", "min_interval_ms", "skip_punctuation", "per_word_pitch",
            "end_sound", "volume", "moods");

    private SpeakerParser() {}

    public static SpeakerDefinition parse(TbId id, JsonObject json, ParseContext ctx) throws ContentException {
        StyleJson.requireFormat(json, ctx, SpeakerDefinition.CURRENT_FORMAT);
        StyleJson.warnUnknownKeys(json, ctx, TOP_LEVEL_KEYS);
        TbId theme = StyleJson.id(json, "theme", ctx, StyleJson.id(json, "box_style", ctx, null));
        VoiceProfile voice = VoiceProfile.SILENT;
        Map<String, VoiceProfile> moodVoices = Map.of();
        JsonObject voiceJson = StyleJson.optionalObject(json, "voice", ctx);
        if (voiceJson != null) {
            ParseContext voiceCtx = ctx.at("voice");
            voice = voice(voiceJson, voiceCtx, VoiceProfile.SILENT);
            moodVoices = moodVoices(voiceJson, voiceCtx, voice);
        }
        try {
            return new SpeakerDefinition(
                    id,
                    displayName(json, ctx),
                    StyleJson.colorSpec(json, "name_color", ctx),
                    StyleJson.id(json, "font", ctx, null),
                    voice,
                    moodVoices,
                    StyleJson.number(json, "text_speed", ctx, SpeakerDefinition.UNSPECIFIED_TEXT_SPEED, 0f, 1000f),
                    theme,
                    portraits(json, ctx),
                    StyleJson.palette(json, "palette", ctx, Palette.EMPTY));
        } catch (IllegalArgumentException e) {
            throw ctx.fail(e.getMessage());
        }
    }

    private static TextSource displayName(JsonObject json, ParseContext ctx) throws ContentException {
        JsonElement element = json.get("display_name");
        if (element == null || element.isJsonNull()) {
            return TextSource.EMPTY;
        }
        ParseContext nameCtx = ctx.at("display_name");
        if (StyleJson.isString(element)) {
            return TextSource.literal(element.getAsString());
        }
        JsonObject name = StyleJson.object(element, nameCtx);
        String key = StyleJson.string(name, "translate", nameCtx, null);
        if (key != null) {
            if (key.isBlank()) {
                throw nameCtx.at("translate").fail("Translation key must not be empty");
            }
            return TextSource.translated(key, StyleJson.string(name, "fallback", nameCtx, null));
        }
        String text = StyleJson.string(name, "text", nameCtx, null);
        if (text != null) {
            return TextSource.literal(text);
        }
        throw nameCtx.fail("Expected a string, {\"translate\": key} or {\"text\": value}");
    }

    private static VoiceProfile voice(JsonObject json, ParseContext ctx, VoiceProfile base) throws ContentException {
        StyleJson.warnUnknownKeys(json, ctx, VOICE_KEYS);
        if (json.has("sound") && json.has("sounds")) {
            throw ctx.fail("Use either \"sound\" or \"sounds\", not both");
        }
        List<TbId> sounds = base.sounds();
        TbId sound = StyleJson.id(json, "sound", ctx, null);
        if (sound != null) {
            sounds = List.of(sound);
        } else if (json.has("sounds")) {
            sounds = soundList(json.get("sounds"), ctx.at("sounds"));
        }
        try {
            return new VoiceProfile(
                    sounds,
                    StyleJson.number(json, "pitch", ctx, base.pitch(), VoiceProfile.MIN_PITCH, VoiceProfile.MAX_PITCH),
                    StyleJson.number(json, "variance", ctx, base.variance(), 0f, VoiceProfile.MAX_VARIANCE),
                    StyleJson.integer(json, "min_interval_ms", ctx, base.minIntervalMs(), 0, VoiceProfile.MAX_MIN_INTERVAL_MS),
                    StyleJson.bool(json, "skip_punctuation", ctx, base.skipPunctuation()),
                    StyleJson.bool(json, "per_word_pitch", ctx, base.perWordPitch()),
                    StyleJson.id(json, "end_sound", ctx, base.endSound()),
                    StyleJson.number(json, "volume", ctx, base.volume(), 0f, VoiceProfile.MAX_VOLUME));
        } catch (IllegalArgumentException e) {
            throw ctx.fail(e.getMessage());
        }
    }

    private static List<TbId> soundList(JsonElement element, ParseContext ctx) throws ContentException {
        if (!element.isJsonArray()) {
            throw ctx.fail("Expected an array of sound ids");
        }
        JsonArray array = element.getAsJsonArray();
        List<TbId> sounds = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            sounds.add(StyleJson.idValue(array.get(i), ctx.at(i)));
        }
        return sounds;
    }

    private static Map<String, VoiceProfile> moodVoices(JsonObject voiceJson, ParseContext voiceCtx, VoiceProfile base)
            throws ContentException {
        JsonObject moods = StyleJson.optionalObject(voiceJson, "moods", voiceCtx);
        if (moods == null) {
            return Map.of();
        }
        ParseContext moodsCtx = voiceCtx.at("moods");
        Map<String, VoiceProfile> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : moods.entrySet()) {
            ParseContext moodCtx = moodsCtx.at(entry.getKey());
            JsonObject moodJson = StyleJson.object(entry.getValue(), moodCtx);
            if (moodJson.has("moods")) {
                throw moodCtx.at("moods").fail("Mood voices cannot nest further moods");
            }
            result.put(entry.getKey(), voice(moodJson, moodCtx, base));
        }
        return result;
    }

    private static Portraits portraits(JsonObject json, ParseContext ctx) throws ContentException {
        JsonElement element = json.get("portraits");
        if (element == null || element.isJsonNull()) {
            return Portraits.NONE;
        }
        ParseContext portraitCtx = ctx.at("portraits");
        if (StyleJson.isString(element)) {
            return new Portraits(false, Map.of(Portraits.NEUTRAL, StyleJson.idValue(element, portraitCtx)));
        }
        JsonObject portraits = StyleJson.object(element, portraitCtx);
        boolean live = StyleJson.bool(portraits, LIVE, portraitCtx, false);
        JsonElement faceValue = portraits.get(FACE);
        boolean faceFlag = faceValue != null && faceValue.isJsonPrimitive() && faceValue.getAsJsonPrimitive().isBoolean();
        boolean face = faceFlag && faceValue.getAsBoolean();
        Map<String, TbId> textures = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : portraits.entrySet()) {
            if (!entry.getKey().equals(LIVE) && !(faceFlag && entry.getKey().equals(FACE))) {
                textures.put(entry.getKey(), StyleJson.idValue(entry.getValue(), portraitCtx.at(entry.getKey())));
            }
        }
        return new Portraits(live, face, textures);
    }
}
