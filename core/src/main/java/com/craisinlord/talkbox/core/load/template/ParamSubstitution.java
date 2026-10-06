package com.craisinlord.talkbox.core.load.template;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ParamSubstitution {
    public static final String PREFIX = "{param.";
    private static final Pattern REFERENCE = Pattern.compile("\\{param\\.([^{}]*)\\}");

    public record Reference(String name, String location) {}

    public record Problem(String location, String message) {}

    private ParamSubstitution() {}

    public static List<Reference> references(JsonElement json) {
        List<Reference> out = new ArrayList<>();
        collect(json, "", out);
        return out;
    }

    public static List<String> keysWithReferences(JsonElement json) {
        List<String> out = new ArrayList<>();
        collectKeys(json, "", out);
        return out;
    }

    public static JsonElement substitute(JsonElement json, Map<String, JsonElement> values, List<Problem> problems) {
        return replace(json, values, "", problems);
    }

    private static void collect(JsonElement json, String location, List<Reference> out) {
        if (json == null || json.isJsonNull()) {
            return;
        }
        if (json.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                collect(entry.getValue(), child(location, entry.getKey()), out);
            }
        } else if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                collect(array.get(i), location + "[" + i + "]", out);
            }
        } else if (json.getAsJsonPrimitive().isString()) {
            Matcher matcher = REFERENCE.matcher(json.getAsString());
            while (matcher.find()) {
                out.add(new Reference(matcher.group(1), location));
            }
        }
    }

    private static void collectKeys(JsonElement json, String location, List<String> out) {
        if (json.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                String at = child(location, entry.getKey());
                if (entry.getKey().contains(PREFIX)) {
                    out.add(at);
                }
                collectKeys(entry.getValue(), at, out);
            }
        } else if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                collectKeys(array.get(i), location + "[" + i + "]", out);
            }
        }
    }

    private static JsonElement replace(JsonElement json, Map<String, JsonElement> values, String location, List<Problem> problems) {
        if (json == null || json.isJsonNull()) {
            return json;
        }
        if (json.isJsonObject()) {
            JsonObject copy = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                copy.add(entry.getKey(), replace(entry.getValue(), values, child(location, entry.getKey()), problems));
            }
            return copy;
        }
        if (json.isJsonArray()) {
            JsonArray array = json.getAsJsonArray();
            JsonArray copy = new JsonArray(array.size());
            for (int i = 0; i < array.size(); i++) {
                copy.add(replace(array.get(i), values, location + "[" + i + "]", problems));
            }
            return copy;
        }
        if (!json.getAsJsonPrimitive().isString()) {
            return json.deepCopy();
        }
        String text = json.getAsString();
        if (!text.contains(PREFIX)) {
            return json.deepCopy();
        }
        Matcher whole = REFERENCE.matcher(text);
        if (whole.matches()) {
            JsonElement value = values.get(whole.group(1));
            if (value == null) {
                problems.add(new Problem(location, "Unknown parameter '" + whole.group(1) + "'"));
                return json.deepCopy();
            }
            return value.deepCopy();
        }
        Matcher matcher = REFERENCE.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String name = matcher.group(1);
            JsonElement value = values.get(name);
            Optional<String> inline = ParamType.inline(value);
            if (value == null) {
                problems.add(new Problem(location, "Unknown parameter '" + name + "'"));
                inline = Optional.of(matcher.group());
            } else if (inline.isEmpty()) {
                problems.add(new Problem(location, "Parameter '" + name + "' holds an object, so it can only fill a whole value, not part of the text \""
                        + text + "\""));
                inline = Optional.of("");
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(inline.get()));
        }
        matcher.appendTail(out);
        return new JsonPrimitive(out.toString());
    }

    private static String child(String location, String key) {
        return location.isEmpty() ? key : location + "." + key;
    }
}
