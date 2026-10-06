package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record TemplateDefinition(TbId id, TbId parent, String description, Map<String, TemplateParam> params, JsonObject body) {
    public TemplateDefinition {
        Objects.requireNonNull(id, "id");
        description = description == null ? "" : description;
        params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
        body = body == null ? new JsonObject() : body.deepCopy();
    }

    public Optional<TbId> parentId() {
        return Optional.ofNullable(parent);
    }

    @Override
    public JsonObject body() {
        return body.deepCopy();
    }
}
