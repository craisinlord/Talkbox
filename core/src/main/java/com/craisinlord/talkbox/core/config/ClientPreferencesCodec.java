package com.craisinlord.talkbox.core.config;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;

public final class ClientPreferencesCodec {
    public static final int CURRENT_VERSION = 1;

    static final String VERSION = "version";
    static final String TEXT_SPEED = "textSpeed";
    static final String AUTO_ADVANCE = "autoAdvance";
    static final String AUTO_ADVANCE_DELAY = "autoAdvanceDelayMillis";
    static final String TEXT_SCALE = "textScale";
    static final String BOX_OPACITY = "boxOpacity";
    static final String REDUCE_MOTION = "reduceMotion";
    static final String DISABLE_CAMERA_MOTION = "disableCameraMotion";
    static final String DISABLE_FOV_CHANGE = "disableFovChange";
    static final String CLEAN_FONT = "cleanFont";
    static final String VOICE_VOLUME = "voiceVolume";
    static final String MUSIC_VOLUME = "musicVolume";
    static final String BACKLOG_SIZE = "backlogSize";
    static final String SHOW_BARKS = "showBarks";
    static final String THEME = "theme";
    static final String SHOW_TOASTS = "showToasts";
    static final String HIGH_CONTRAST = "highContrast";

    private ClientPreferencesCodec() {
    }

    public record Decoded(ClientPreferences preferences, Map<String, JsonElement> unknownKeys) {
    }

    public static JsonObject toJson(ClientPreferences prefs) {
        JsonObject json = new JsonObject();
        json.addProperty(VERSION, CURRENT_VERSION);
        json.addProperty(TEXT_SPEED, prefs.textSpeed().serializedName());
        json.addProperty(AUTO_ADVANCE, prefs.autoAdvance());
        json.addProperty(AUTO_ADVANCE_DELAY, prefs.autoAdvanceDelayMillis());
        json.addProperty(TEXT_SCALE, prefs.textScale());
        json.addProperty(BOX_OPACITY, prefs.boxOpacity());
        json.addProperty(REDUCE_MOTION, prefs.reduceMotion());
        json.addProperty(DISABLE_CAMERA_MOTION, prefs.disableCameraMotion());
        json.addProperty(DISABLE_FOV_CHANGE, prefs.disableFovChange());
        json.addProperty(CLEAN_FONT, prefs.cleanFont());
        json.addProperty(VOICE_VOLUME, prefs.voiceVolume());
        json.addProperty(MUSIC_VOLUME, prefs.musicVolume());
        json.addProperty(BACKLOG_SIZE, prefs.backlogSize());
        json.addProperty(SHOW_BARKS, prefs.showBarks());
        json.addProperty(THEME, prefs.hasThemeOverride() ? prefs.themeOverride().toString() : "");
        json.addProperty(SHOW_TOASTS, prefs.showToasts());
        json.addProperty(HIGH_CONTRAST, prefs.highContrast());
        return json;
    }

    public static Decoded fromJson(JsonObject json, List<String> warnings) {
        ClientPreferences d = ClientPreferences.DEFAULTS;
        ConfigReader reader = new ConfigReader(json, "", warnings);
        reader.integer(VERSION, CURRENT_VERSION, 1, Integer.MAX_VALUE);
        TextSpeed speed = reader.string(TEXT_SPEED).map(name -> TextSpeed.byName(name).orElseGet(() -> {
            warnings.add(TEXT_SPEED + " '" + name + "' is unknown; using " + d.textSpeed().serializedName());
            return d.textSpeed();
        })).orElse(d.textSpeed());
        ClientPreferences prefs = new ClientPreferences(
                speed,
                reader.bool(AUTO_ADVANCE, d.autoAdvance()),
                reader.integer(AUTO_ADVANCE_DELAY, d.autoAdvanceDelayMillis(), ClientPreferences.MIN_AUTO_ADVANCE_DELAY, ClientPreferences.MAX_AUTO_ADVANCE_DELAY),
                reader.number(TEXT_SCALE, d.textScale(), ClientPreferences.MIN_TEXT_SCALE, ClientPreferences.MAX_TEXT_SCALE),
                reader.number(BOX_OPACITY, d.boxOpacity(), 0, 1),
                reader.bool(REDUCE_MOTION, d.reduceMotion()),
                reader.bool(DISABLE_CAMERA_MOTION, d.disableCameraMotion()),
                reader.bool(DISABLE_FOV_CHANGE, d.disableFovChange()),
                reader.bool(CLEAN_FONT, d.cleanFont()),
                reader.number(VOICE_VOLUME, d.voiceVolume(), 0, 1),
                reader.number(MUSIC_VOLUME, d.musicVolume(), 0, 1),
                reader.integer(BACKLOG_SIZE, d.backlogSize(), 0, ClientPreferences.MAX_BACKLOG_SIZE),
                reader.bool(SHOW_BARKS, d.showBarks()),
                theme(reader, warnings),
                reader.bool(SHOW_TOASTS, d.showToasts()),
                reader.bool(HIGH_CONTRAST, d.highContrast()));
        return new Decoded(prefs, reader.unknownEntries());
    }

    private static TbId theme(ConfigReader reader, List<String> warnings) {
        String raw = reader.string(THEME).orElse("").trim();
        if (raw.isEmpty()) {
            return null;
        }
        TbId id = TbId.tryParse(raw, TbId.DEFAULT_NAMESPACE);
        if (id == null) {
            warnings.add(THEME + " '" + raw + "' is not a valid id; using the authored theme");
        }
        return id;
    }
}
