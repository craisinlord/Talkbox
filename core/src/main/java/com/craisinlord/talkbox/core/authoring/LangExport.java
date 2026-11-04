package com.craisinlord.talkbox.core.authoring;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public record LangExport(Map<String, String> entries, List<String> withoutText) {
    public static final String SOURCE_LANGUAGE = "en_us";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public enum Format {
        JSON, REPORT;

        public static Format parse(String text) {
            if (text == null || text.isBlank()) {
                return JSON;
            }
            for (Format format : values()) {
                if (format.name().equalsIgnoreCase(text.strip())) {
                    return format;
                }
            }
            throw new IllegalArgumentException("Unknown lang format '" + text.strip().toLowerCase(Locale.ROOT) + "' (use "
                    + String.join(" or ", AuthoringTools.LANG_FORMATS) + ")");
        }
    }

    public LangExport {
        entries = new TreeMap<>(entries);
        withoutText = List.copyOf(withoutText);
    }

    public static LangExport build(AuthoringPack pack, ExportScope scope) {
        LangKeys keys = pack.langKeys().within(scope);
        Map<String, String> source = pack.langAssets().languages().getOrDefault(SOURCE_LANGUAGE, Map.of());
        Map<String, String> entries = new TreeMap<>();
        List<String> withoutText = new ArrayList<>();
        for (String key : keys.uses().keySet()) {
            Optional<String> text = keys.fallback(key).or(() -> Optional.ofNullable(source.get(key)));
            if (text.isPresent()) {
                entries.put(key, text.get());
            } else {
                withoutText.add(key);
            }
        }
        return new LangExport(entries, withoutText);
    }

    public String render() {
        JsonObject json = new JsonObject();
        entries.forEach(json::addProperty);
        return GSON.toJson(json) + "\n";
    }
}
