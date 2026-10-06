package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.google.gson.JsonElement;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record TemplateInstance(TbId dialogue, TbId template, ContentKey owner, String location, Map<String, JsonElement> values,
        Map<String, ParamType> types) {
    public TemplateInstance {
        Objects.requireNonNull(dialogue, "dialogue");
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(owner, "owner");
        location = location == null ? "" : location;
        Map<String, JsonElement> copy = new LinkedHashMap<>();
        values.forEach((key, value) -> copy.put(key, value.deepCopy()));
        values = Collections.unmodifiableMap(copy);
        types = Collections.unmodifiableMap(new LinkedHashMap<>(types));
    }

    public boolean inline() {
        return !owner.category().equals(ContentCategories.DIALOGUE);
    }
}
