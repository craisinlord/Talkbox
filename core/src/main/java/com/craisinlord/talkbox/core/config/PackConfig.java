package com.craisinlord.talkbox.core.config;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record PackConfig(
        int configVersion,
        int wandPermissionLevel,
        boolean devMode,
        TbId defaultTheme,
        Limits limits,
        FeatureToggles features,
        ServerRules server,
        EditorRules editor,
        Map<String, JsonElement> unknownKeys) {

    public static final int CURRENT_VERSION = 1;
    public static final TbId DEFAULT_THEME = TbId.talkbox("default");
    public static final PackConfig DEFAULTS = new PackConfig(
            CURRENT_VERSION, 2, false, DEFAULT_THEME, Limits.DEFAULTS, FeatureToggles.DEFAULTS, ServerRules.DEFAULTS, EditorRules.DEFAULTS, Map.of());

    public PackConfig {
        Objects.requireNonNull(defaultTheme, "defaultTheme");
        Objects.requireNonNull(limits, "limits");
        Objects.requireNonNull(features, "features");
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(editor, "editor");
        unknownKeys = copyOf(unknownKeys);
    }

    public PackConfig(int configVersion, int wandPermissionLevel, boolean devMode, TbId defaultTheme, Limits limits, FeatureToggles features,
            ServerRules server, Map<String, JsonElement> unknownKeys) {
        this(configVersion, wandPermissionLevel, devMode, defaultTheme, limits, features, server, EditorRules.DEFAULTS, unknownKeys);
    }

    public PackConfig withEditor(EditorRules rules) {
        return new PackConfig(configVersion, wandPermissionLevel, devMode, defaultTheme, limits, features, server, rules, unknownKeys);
    }

    @Override
    public Map<String, JsonElement> unknownKeys() {
        return copyOf(unknownKeys);
    }

    public SyncedServerSettings syncedSettings() {
        return SyncedServerSettings.from(this);
    }

    private static Map<String, JsonElement> copyOf(Map<String, JsonElement> source) {
        Map<String, JsonElement> copy = new LinkedHashMap<>();
        source.forEach((key, value) -> copy.put(key, value.deepCopy()));
        return Collections.unmodifiableMap(copy);
    }

    public record Limits(int maxNodesPerDialogue, int maxChoices, int maxStepsPerTick, int maxSeenRefs, int maxTakenChoices, int maxNodeVisits) {
        public static final Limits DEFAULTS = new Limits(512, 9, 256, 4096, 65_536, 65_536);
    }

    public record ServerRules(boolean allowSkipCutscenes, boolean pauseSingleplayer, boolean allowInstantText, boolean endOnDamage) {
        public static final ServerRules DEFAULTS = new ServerRules(true, true, true, false);
    }

    public record EditorRules(Access enabled, int maxFileBytes, boolean allowPowerful, int historyPerFile) {
        public static final EditorRules DEFAULTS = new EditorRules(Access.AUTO, 524_288, true, 50);

        public enum Access {
            AUTO, ON, OFF
        }

        public EditorRules {
            Objects.requireNonNull(enabled, "enabled");
        }
    }

    public record FeatureToggles(Map<String, Boolean> toggles) {
        public static final FeatureToggles DEFAULTS = new FeatureToggles(defaultToggles());

        public FeatureToggles {
            toggles = Collections.unmodifiableMap(new LinkedHashMap<>(toggles));
        }

        public boolean isEnabled(String feature) {
            return toggles.getOrDefault(feature, true);
        }

        public boolean isKnown(String feature) {
            return DEFAULTS.toggles.containsKey(feature);
        }

        private static Map<String, Boolean> defaultToggles() {
            Map<String, Boolean> defaults = new LinkedHashMap<>();
            defaults.put("quests", true);
            defaults.put("trades", true);
            defaults.put("journal", true);
            defaults.put("questMarkers", true);
            defaults.put("cutscenes", true);
            defaults.put("voiceBlips", true);
            defaults.put("globalPacks", true);
            defaults.put("npcBehaviors", true);
            defaults.put("triggers", true);
            defaults.put("relationships", true);
            defaults.put("questWaypoints", true);
            defaults.put("devFileWatcher", true);
            defaults.put("itemToasts", true);
            defaults.put("airshipLiftOff", true);
            defaults.put("teamRelationships", false);
            return defaults;
        }
    }
}
