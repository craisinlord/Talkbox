package com.craisinlord.talkbox.core.relationship.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.relationship.FactionDefinition;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FactionParser {
    public static final int MAX_RELATIONS = 64;
    private static final String[] FIELDS = {
        JsonFields.SCHEMA, FormatChain.FIELD, "name", "description", "profile", "start", "spill", "relations", "journal"
    };

    private FactionParser() {}

    public static FactionDefinition parse(TbId id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        TextSource name = fields.has("name") ? fields.requireText("name") : TextSource.literal(id.toString());
        TextSource description = fields.optText("description");
        TbId profile = fields.has("profile") ? JsonFields.parseId(fields.requireString("profile"), ctx.defaultNamespace(), fields.at("profile")) : null;
        Double start = null;
        if (fields.has("start")) {
            start = JsonFields.asNumber(fields.get("start"), fields.at("start"));
            if (!Double.isFinite(start)) {
                throw fields.at("start").fail("Expected a finite number");
            }
        }
        double spill = fields.optDouble("spill", FactionDefinition.DEFAULT_SPILL);
        if (!Double.isFinite(spill)) {
            throw fields.at("spill").fail("Expected a finite number");
        }
        Map<TbId, Double> relations = new LinkedHashMap<>();
        if (fields.has("relations")) {
            JsonObject obj = JsonFields.object(fields.get("relations"), fields.at("relations"));
            if (obj.size() > MAX_RELATIONS) {
                throw fields.at("relations").fail("A faction can have at most " + MAX_RELATIONS + " relations");
            }
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                ParseContext at = fields.at("relations").at(entry.getKey());
                TbId other = JsonFields.parseId(entry.getKey(), ctx.defaultNamespace(), at);
                double factor = JsonFields.asNumber(entry.getValue(), at);
                if (!Double.isFinite(factor)) {
                    throw at.fail("Expected a finite number");
                }
                relations.put(other, factor);
            }
        }
        FactionDefinition faction = new FactionDefinition(id, name, description, profile, start, spill, relations, fields.optBool("journal", true));
        fields.finish();
        return faction;
    }
}
