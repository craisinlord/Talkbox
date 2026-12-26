package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

public enum ParamType {
    STRING("string", "a string"),
    NUMBER("number", "a number"),
    BOOLEAN("boolean", "true or false"),
    ID("id", "an id such as \"mypack:thing\""),
    TEXT("text", "text: a string or {\"translate\": ..., \"fallback\": ...}"),
    ITEM("item", "an item: an id, a #tag or {\"item\" or \"tag\": ...}"),
    DIALOGUE("dialogue", "a dialogue id, optionally with #node");

    private final String serializedName;
    private final String expected;

    ParamType(String serializedName, String expected) {
        this.serializedName = serializedName;
        this.expected = expected;
    }

    public String serializedName() {
        return serializedName;
    }

    public String expected() {
        return expected;
    }

    public static Optional<ParamType> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        if (wanted.equals("markup")) {
            return Optional.of(TEXT);
        }
        return Arrays.stream(values()).filter(type -> type.serializedName.equals(wanted)).findFirst();
    }

    public static List<String> names() {
        return Arrays.stream(values()).map(ParamType::serializedName).collect(Collectors.toList());
    }

    public boolean accepts(JsonElement value) {
        if (value == null || value.isJsonNull()) {
            return false;
        }
        switch (this) {
            case STRING:
                return isString(value);
            case NUMBER:
                return value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
            case BOOLEAN:
                return value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
            case ID:
                return isString(value) && validId(value.getAsString());
            case TEXT:
                return isString(value) || isTranslated(value);
            case ITEM:
                return isItem(value);
            case DIALOGUE:
                return isString(value) && validDialogue(value.getAsString());
            default:
                return false;
        }
    }

    public JsonElement qualify(JsonElement value, String namespace) {
        if ((this == ID || this == DIALOGUE) && isString(value)) {
            return new JsonPrimitive(NamespaceFill.id(value.getAsString(), namespace));
        }
        return value.deepCopy();
    }

    public static Optional<String> inline(JsonElement value) {
        if (value == null || value.isJsonNull()) {
            return Optional.empty();
        }
        if (isString(value)) {
            return Optional.of(value.getAsString());
        }
        if (value.isJsonPrimitive()) {
            JsonPrimitive primitive = value.getAsJsonPrimitive();
            if (primitive.isBoolean()) {
                return Optional.of(Boolean.toString(primitive.getAsBoolean()));
            }
            if (primitive.isNumber()) {
                return Optional.of(number(primitive));
            }
        }
        return Optional.empty();
    }

    public static Optional<TbId> dialogueId(String value, String defaultNamespace) {
        int hash = value.indexOf('#');
        return Optional.ofNullable(TbId.tryParse(hash >= 0 ? value.substring(0, hash) : value, defaultNamespace));
    }

    public static Optional<String> dialogueNode(String value) {
        int hash = value.indexOf('#');
        return hash >= 0 ? Optional.of(value.substring(hash + 1)) : Optional.empty();
    }

    private static String number(JsonPrimitive primitive) {
        double value = primitive.getAsDouble();
        if (value == 0) {
            return "0";
        }
        if (!Double.isFinite(value)) {
            return primitive.getAsString();
        }
        BigDecimal decimal = primitive.getAsBigDecimal().stripTrailingZeros();
        return decimal.scale() <= 0 ? decimal.toBigInteger().toString() : decimal.toPlainString();
    }

    private static boolean isString(JsonElement value) {
        return value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
    }

    private static boolean validId(String value) {
        return !value.isBlank() && TbId.tryParse(value, TbId.DEFAULT_NAMESPACE) != null;
    }

    private static boolean validDialogue(String value) {
        int hash = value.indexOf('#');
        if (hash < 0) {
            return validId(value);
        }
        String node = value.substring(hash + 1);
        return validId(value.substring(0, hash)) && !node.isEmpty() && Keys.isValid(node);
    }

    private static boolean isTranslated(JsonElement value) {
        if (!value.isJsonObject()) {
            return false;
        }
        JsonObject obj = value.getAsJsonObject();
        if (!obj.has("translate") || !isString(obj.get("translate")) || obj.get("translate").getAsString().isBlank()) {
            return false;
        }
        for (String key : obj.keySet()) {
            if (!key.equals("translate") && !key.equals("fallback") && !key.equals("values")) {
                return false;
            }
        }
        return !obj.has("fallback") || isString(obj.get("fallback"));
    }

    private static boolean isItem(JsonElement value) {
        if (isString(value)) {
            String text = value.getAsString();
            return validId(text.startsWith("#") ? text.substring(1) : text);
        }
        if (!value.isJsonObject()) {
            return false;
        }
        JsonObject obj = value.getAsJsonObject();
        JsonElement item = obj.get("item");
        JsonElement tag = obj.get("tag");
        if (item != null && tag != null) {
            return false;
        }
        JsonElement id = item != null ? item : tag;
        return id != null && isString(id) && validId(id.getAsString().replaceFirst("^#", ""));
    }
}
