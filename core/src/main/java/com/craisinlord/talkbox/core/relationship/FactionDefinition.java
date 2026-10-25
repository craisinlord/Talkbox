package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record FactionDefinition(
        TbId id,
        TextSource name,
        TextSource description,
        TbId profile,
        Double start,
        double spill,
        Map<TbId, Double> relations,
        boolean journal) {
    public static final double DEFAULT_SPILL = 0.25;

    public FactionDefinition {
        Objects.requireNonNull(id, "id");
        name = name == null ? TextSource.literal(id.toString()) : name;
        description = description == null ? TextSource.EMPTY : description;
        relations = relations == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(relations));
        if (!Double.isFinite(spill)) {
            throw new IllegalArgumentException("spill must be finite");
        }
    }

    public TbId profileOrDefault() {
        return profile == null ? RelationshipProfile.DEFAULT_ID : profile;
    }
}
