package com.craisinlord.talkbox.core.config;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Objects;

public record SyncedServerSettings(
        boolean allowSkipCutscenes,
        boolean pauseSingleplayer,
        boolean allowInstantText,
        boolean devMode,
        TbId defaultTheme,
        boolean journal,
        boolean voiceBlips,
        boolean editor) {

    public static final SyncedServerSettings DEFAULTS = from(PackConfig.DEFAULTS);

    static final String ALLOW_SKIP_CUTSCENES = "allowSkipCutscenes";
    static final String PAUSE_SINGLEPLAYER = "pauseSingleplayer";
    static final String ALLOW_INSTANT_TEXT = "allowInstantText";
    static final String DEV_MODE = "devMode";
    static final String DEFAULT_THEME = "defaultTheme";
    static final String JOURNAL = "journal";
    static final String VOICE_BLIPS = "voiceBlips";
    static final String EDITOR = "editor";

    public SyncedServerSettings {
        Objects.requireNonNull(defaultTheme, "defaultTheme");
    }

    public SyncedServerSettings(boolean allowSkipCutscenes, boolean pauseSingleplayer, boolean allowInstantText, boolean devMode, TbId defaultTheme) {
        this(allowSkipCutscenes, pauseSingleplayer, allowInstantText, devMode, defaultTheme, true, true, false);
    }

    public static SyncedServerSettings from(PackConfig config) {
        PackConfig.ServerRules rules = config.server();
        return new SyncedServerSettings(rules.allowSkipCutscenes(), rules.pauseSingleplayer(), rules.allowInstantText(),
                config.devMode(), config.defaultTheme(), config.features().isEnabled(JOURNAL), config.features().isEnabled(VOICE_BLIPS), false);
    }

    public SyncedServerSettings(boolean allowSkipCutscenes, boolean pauseSingleplayer, boolean allowInstantText, boolean devMode, TbId defaultTheme,
            boolean journal, boolean voiceBlips) {
        this(allowSkipCutscenes, pauseSingleplayer, allowInstantText, devMode, defaultTheme, journal, voiceBlips, false);
    }

    public SyncedServerSettings withEditor(boolean allowed) {
        return new SyncedServerSettings(allowSkipCutscenes, pauseSingleplayer, allowInstantText, devMode, defaultTheme, journal, voiceBlips, allowed);
    }

    public TextSpeed effectiveTextSpeed(TextSpeed preferred) {
        return preferred.isInstant() && !allowInstantText ? TextSpeed.FAST : preferred;
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty(ALLOW_SKIP_CUTSCENES, allowSkipCutscenes);
        json.addProperty(PAUSE_SINGLEPLAYER, pauseSingleplayer);
        json.addProperty(ALLOW_INSTANT_TEXT, allowInstantText);
        json.addProperty(DEV_MODE, devMode);
        json.addProperty(DEFAULT_THEME, defaultTheme.toString());
        json.addProperty(JOURNAL, journal);
        json.addProperty(VOICE_BLIPS, voiceBlips);
        json.addProperty(EDITOR, editor);
        return json;
    }

    public static SyncedServerSettings fromJson(JsonObject json) {
        ConfigReader reader = new ConfigReader(json, "", new ArrayList<>());
        return new SyncedServerSettings(
                reader.bool(ALLOW_SKIP_CUTSCENES, DEFAULTS.allowSkipCutscenes),
                reader.bool(PAUSE_SINGLEPLAYER, DEFAULTS.pauseSingleplayer),
                reader.bool(ALLOW_INSTANT_TEXT, DEFAULTS.allowInstantText),
                reader.bool(DEV_MODE, DEFAULTS.devMode),
                reader.id(DEFAULT_THEME, DEFAULTS.defaultTheme),
                reader.bool(JOURNAL, DEFAULTS.journal),
                reader.bool(VOICE_BLIPS, DEFAULTS.voiceBlips),
                reader.bool(EDITOR, false));
    }
}
