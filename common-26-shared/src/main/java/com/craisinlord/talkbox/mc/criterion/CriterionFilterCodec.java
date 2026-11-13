package com.craisinlord.talkbox.mc.criterion;

import com.craisinlord.talkbox.core.criterion.CriterionFilter;
import com.craisinlord.talkbox.core.criterion.CriterionType;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.Map;
import java.util.stream.Stream;

public final class CriterionFilterCodec extends MapCodec<CriterionFilter> {
    public static final String PLAYER = "player";

    private final CriterionType type;

    public CriterionFilterCodec(CriterionType type) {
        this.type = type;
    }

    @Override
    public <T> Stream<T> keys(DynamicOps<T> ops) {
        return type.fields().stream().map(ops::createString);
    }

    @Override
    public <T> DataResult<CriterionFilter> decode(DynamicOps<T> ops, MapLike<T> input) {
        JsonObject json = new JsonObject();
        input.entries().forEach((Pair<T, T> entry) -> ops.getStringValue(entry.getFirst()).result()
                .filter(key -> !PLAYER.equals(key))
                .ifPresent(key -> json.add(key, ops.convertTo(JsonOps.INSTANCE, entry.getSecond()))));
        try {
            return DataResult.success(CriterionFilter.parse(type, json));
        } catch (IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }

    @Override
    public <T> RecordBuilder<T> encode(CriterionFilter filter, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        for (Map.Entry<String, JsonElement> entry : filter.toJson().entrySet()) {
            prefix.add(entry.getKey(), JsonOps.INSTANCE.convertTo(ops, entry.getValue()));
        }
        return prefix;
    }
}
