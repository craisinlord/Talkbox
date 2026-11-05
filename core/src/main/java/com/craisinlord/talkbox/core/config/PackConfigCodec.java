package com.craisinlord.talkbox.core.config;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PackConfigCodec {
    static final String CONFIG_VERSION = "configVersion";
    static final String WAND_PERMISSION_LEVEL = "wandPermissionLevel";
    static final String DEV_MODE = "devMode";
    static final String DEFAULT_THEME = "defaultTheme";
    static final String LIMITS = "limits";
    static final String MAX_NODES = "maxNodesPerDialogue";
    static final String MAX_CHOICES = "maxChoices";
    static final String MAX_STEPS = "maxStepsPerTick";
    static final String MAX_SEEN = "maxSeenRefs";
    static final String MAX_TAKEN = "maxTakenChoices";
    static final String MAX_VISITS = "maxNodeVisits";
    static final String FEATURES = "features";
    static final String SERVER = "server";
    static final String ALLOW_SKIP_CUTSCENES = "allowSkipCutscenes";
    static final String PAUSE_SINGLEPLAYER = "pauseSingleplayer";
    static final String ALLOW_INSTANT_TEXT = "allowInstantText";
    static final String END_ON_DAMAGE = "endOnDamage";

    static final String EDITOR = "editor";
    static final String EDITOR_ENABLED = "enabled";
    static final String EDITOR_MAX_FILE = "maxFileBytes";
    static final String EDITOR_POWERFUL = "allowPowerful";
    static final String EDITOR_HISTORY = "historyPerFile";
    private static final String AUTO = "auto";

    private PackConfigCodec() {
    }

    public static JsonObject toJson(PackConfig config) {
        JsonObject json = new JsonObject();
        json.addProperty(CONFIG_VERSION, config.configVersion());
        json.addProperty(WAND_PERMISSION_LEVEL, config.wandPermissionLevel());
        json.addProperty(DEV_MODE, config.devMode());
        json.addProperty(DEFAULT_THEME, config.defaultTheme().toString());
        JsonObject limits = new JsonObject();
        limits.addProperty(MAX_NODES, config.limits().maxNodesPerDialogue());
        limits.addProperty(MAX_CHOICES, config.limits().maxChoices());
        limits.addProperty(MAX_STEPS, config.limits().maxStepsPerTick());
        limits.addProperty(MAX_SEEN, config.limits().maxSeenRefs());
        limits.addProperty(MAX_TAKEN, config.limits().maxTakenChoices());
        limits.addProperty(MAX_VISITS, config.limits().maxNodeVisits());
        json.add(LIMITS, limits);
        JsonObject features = new JsonObject();
        config.features().toggles().forEach(features::addProperty);
        json.add(FEATURES, features);
        JsonObject server = new JsonObject();
        server.addProperty(ALLOW_SKIP_CUTSCENES, config.server().allowSkipCutscenes());
        server.addProperty(PAUSE_SINGLEPLAYER, config.server().pauseSingleplayer());
        server.addProperty(ALLOW_INSTANT_TEXT, config.server().allowInstantText());
        server.addProperty(END_ON_DAMAGE, config.server().endOnDamage());
        json.add(SERVER, server);
        JsonObject editor = new JsonObject();
        PackConfig.EditorRules rules = config.editor();
        if (rules.enabled() == PackConfig.EditorRules.Access.AUTO) {
            editor.addProperty(EDITOR_ENABLED, AUTO);
        } else {
            editor.addProperty(EDITOR_ENABLED, rules.enabled() == PackConfig.EditorRules.Access.ON);
        }
        editor.addProperty(EDITOR_MAX_FILE, rules.maxFileBytes());
        editor.addProperty(EDITOR_POWERFUL, rules.allowPowerful());
        editor.addProperty(EDITOR_HISTORY, rules.historyPerFile());
        json.add(EDITOR, editor);
        return json;
    }

    public static PackConfig fromJson(JsonObject json, List<String> warnings) {
        PackConfig defaults = PackConfig.DEFAULTS;
        ConfigReader root = new ConfigReader(json, "", warnings);
        int version = root.integer(CONFIG_VERSION, PackConfig.CURRENT_VERSION, 1, Integer.MAX_VALUE);
        if (version > PackConfig.CURRENT_VERSION) {
            warnings.add(CONFIG_VERSION + " " + version + " is newer than supported " + PackConfig.CURRENT_VERSION + "; unknown settings are ignored");
        }
        int wandLevel = root.integer(WAND_PERMISSION_LEVEL, defaults.wandPermissionLevel(), 0, 4);
        boolean devMode = root.bool(DEV_MODE, defaults.devMode());
        TbId theme = root.id(DEFAULT_THEME, defaults.defaultTheme());
        Map<String, JsonElement> unknown = new LinkedHashMap<>();
        PackConfig.Limits limits = root.child(LIMITS).map(reader -> readLimits(reader, unknown)).orElse(PackConfig.Limits.DEFAULTS);
        PackConfig.FeatureToggles features = readFeatures(root, warnings);
        PackConfig.ServerRules server = root.child(SERVER).map(reader -> readServer(reader, unknown)).orElse(PackConfig.ServerRules.DEFAULTS);
        PackConfig.EditorRules editor = root.child(EDITOR).map(reader -> readEditor(reader, unknown, warnings)).orElse(PackConfig.EditorRules.DEFAULTS);
        Map<String, JsonElement> topLevel = root.unknownEntries();
        topLevel.putAll(unknown);
        topLevel.keySet().forEach(key -> warnings.add("Unknown key '" + key + "' ignored"));
        return new PackConfig(version, wandLevel, devMode, theme, limits, features, server, editor, topLevel);
    }

    private static PackConfig.Limits readLimits(ConfigReader reader, Map<String, JsonElement> unknown) {
        PackConfig.Limits defaults = PackConfig.Limits.DEFAULTS;
        PackConfig.Limits limits = new PackConfig.Limits(
                reader.integer(MAX_NODES, defaults.maxNodesPerDialogue(), 1, 100_000),
                reader.integer(MAX_CHOICES, defaults.maxChoices(), 1, 64),
                reader.integer(MAX_STEPS, defaults.maxStepsPerTick(), 1, 100_000),
                reader.integer(MAX_SEEN, defaults.maxSeenRefs(), 16, 1_000_000),
                reader.integer(MAX_TAKEN, defaults.maxTakenChoices(), 16, 1_000_000),
                reader.integer(MAX_VISITS, defaults.maxNodeVisits(), 16, 1_000_000));
        unknown.putAll(reader.unknownEntries());
        return limits;
    }

    private static PackConfig.ServerRules readServer(ConfigReader reader, Map<String, JsonElement> unknown) {
        PackConfig.ServerRules defaults = PackConfig.ServerRules.DEFAULTS;
        PackConfig.ServerRules rules = new PackConfig.ServerRules(
                reader.bool(ALLOW_SKIP_CUTSCENES, defaults.allowSkipCutscenes()),
                reader.bool(PAUSE_SINGLEPLAYER, defaults.pauseSingleplayer()),
                reader.bool(ALLOW_INSTANT_TEXT, defaults.allowInstantText()),
                reader.bool(END_ON_DAMAGE, defaults.endOnDamage()));
        unknown.putAll(reader.unknownEntries());
        return rules;
    }

    private static PackConfig.EditorRules readEditor(ConfigReader reader, Map<String, JsonElement> unknown, List<String> warnings) {
        PackConfig.EditorRules defaults = PackConfig.EditorRules.DEFAULTS;
        JsonElement enabled = reader.element(EDITOR_ENABLED);
        PackConfig.EditorRules.Access access = defaults.enabled();
        if (enabled instanceof JsonPrimitive primitive && primitive.isBoolean()) {
            access = primitive.getAsBoolean() ? PackConfig.EditorRules.Access.ON : PackConfig.EditorRules.Access.OFF;
        } else if (enabled != null && !(enabled instanceof JsonPrimitive text && text.isString() && text.getAsString().equals(AUTO))) {
            access = PackConfig.EditorRules.Access.OFF;
            warnings.add(EDITOR + "." + EDITOR_ENABLED + " must be \"auto\", true or false; the editor is off");
        }
        PackConfig.EditorRules rules = new PackConfig.EditorRules(access,
                reader.integer(EDITOR_MAX_FILE, defaults.maxFileBytes(), 1_024, 4_194_304),
                reader.bool(EDITOR_POWERFUL, defaults.allowPowerful()),
                reader.integer(EDITOR_HISTORY, defaults.historyPerFile(), 1, 1_000));
        unknown.putAll(reader.unknownEntries());
        return rules;
    }

    private static PackConfig.FeatureToggles readFeatures(ConfigReader root, List<String> warnings) {
        Map<String, Boolean> toggles = new LinkedHashMap<>(PackConfig.FeatureToggles.DEFAULTS.toggles());
        Optional<ConfigReader> reader = root.child(FEATURES);
        if (reader.isEmpty()) {
            return new PackConfig.FeatureToggles(toggles);
        }
        reader.get().unknownEntries().forEach((path, value) -> {
            String name = path.substring((FEATURES + ".").length());
            if (value instanceof JsonPrimitive primitive && primitive.isBoolean()) {
                if (!PackConfig.FeatureToggles.DEFAULTS.toggles().containsKey(name)) {
                    warnings.add("Unknown feature '" + name + "' kept but has no built-in meaning");
                }
                toggles.put(name, primitive.getAsBoolean());
            } else {
                warnings.add(path + " must be a boolean; using default");
            }
        });
        return new PackConfig.FeatureToggles(toggles);
    }
}
