package com.craisinlord.talkbox.core.load.template;

import com.google.gson.JsonElement;
import java.util.Objects;

public record TemplateParam(String name, ParamType type, JsonElement defaultValue, boolean required, String description) {
    public TemplateParam {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        defaultValue = defaultValue == null || defaultValue.isJsonNull() ? null : defaultValue.deepCopy();
        description = description == null ? "" : description;
    }

    public boolean hasDefault() {
        return defaultValue != null;
    }

    public static boolean isValidName(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_')) {
                return false;
            }
        }
        return true;
    }
}
