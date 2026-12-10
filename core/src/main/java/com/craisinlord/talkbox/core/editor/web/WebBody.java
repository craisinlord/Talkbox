package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;

record WebBody(JsonObject json) {
    static WebBody of(byte[] body) throws WebException {
        try {
            JsonElement json = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
            if (json.isJsonObject()) {
                return new WebBody(json.getAsJsonObject());
            }
        } catch (RuntimeException | StackOverflowError e) {
            throw strange();
        }
        throw strange();
    }

    static WebException strange() {
        return new WebException(400, "Not a request this page sends");
    }

    TbId id(String name) throws WebException {
        TbId id = TbId.tryParse(text(name), TbId.DEFAULT_NAMESPACE);
        if (id == null) {
            throw new WebException(400, "That is not an id");
        }
        return id;
    }

    String text(String name) throws WebException {
        String text = textOrNull(name);
        if (text == null) {
            throw strange();
        }
        return text;
    }

    String textOrNull(String name) throws WebException {
        JsonElement value = json.get(name);
        if (value == null || value.isJsonNull()) {
            return null;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw strange();
        }
        return value.getAsString();
    }

    boolean flag(String name) {
        return json.has(name) && json.get(name).isJsonPrimitive() && json.get(name).getAsBoolean();
    }

    int integer(String name) throws WebException {
        JsonElement value = json.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) throw strange();
        try {
            return value.getAsInt();
        } catch (RuntimeException e) {
            throw strange();
        }
    }

    JsonArray list(String name) throws WebException {
        if (!json.has(name) || !json.get(name).isJsonArray()) {
            throw strange();
        }
        return json.getAsJsonArray(name);
    }
}
