package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record BiomeCondition(List<TbId> biomes, List<TbId> tags) implements Condition {
    public BiomeCondition {
        biomes = List.copyOf(biomes);
        tags = List.copyOf(tags);
        if (biomes.isEmpty() && tags.isEmpty()) {
            throw new IllegalArgumentException("biomes must not be empty");
        }
    }

    public BiomeCondition(List<TbId> biomes) {
        this(biomes, List.of());
    }

    public static BiomeCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        JsonElement raw = JsonFields.require(obj, "biome", ctx);
        ParseContext at = ctx.at("biome");
        List<TbId> biomes = new ArrayList<>();
        List<TbId> tags = new ArrayList<>();
        if (raw.isJsonArray()) {
            JsonArray array = raw.getAsJsonArray();
            if (array.isEmpty()) {
                throw at.fail("Expected at least one id");
            }
            for (int i = 0; i < array.size(); i++) {
                addEntry(JsonFields.asToken(array.get(i), at.at(i)), at.at(i), biomes, tags);
            }
        } else {
            addEntry(JsonFields.asToken(raw, at), at, biomes, tags);
        }
        return new BiomeCondition(biomes, tags);
    }

    private static void addEntry(String text, ParseContext ctx, List<TbId> biomes, List<TbId> tags) throws ContentException {
        if (text.startsWith("#")) {
            tags.add(JsonFields.parseId(text.substring(1), ContextRefs.MINECRAFT, ctx));
        } else {
            biomes.add(JsonFields.parseId(text, ContextRefs.MINECRAFT, ctx));
        }
    }

    @Override
    public boolean test(EvalContext ctx) {
        if (biomes.contains(ctx.world().biome())) {
            return true;
        }
        for (TbId tag : tags) {
            if (ctx.world().isInBiomeTag(tag)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String describe() {
        return "In biome " + Stream.concat(biomes.stream().map(TbId::toString), tags.stream().map(tag -> "#" + tag))
                .collect(Collectors.joining(" or "));
    }
}
