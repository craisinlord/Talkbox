package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class AppearanceParser {
    static final List<String> SLOTS = List.of("mainhand", "offhand", "head", "chest", "legs", "feet");

    static final String NO_MODEL = "none";

    private static final String PNG = ".png";

    private AppearanceParser() {}

    static NpcDefinition.Appearance parse(JsonElement json, NpcDefinition.Appearance base, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "entity_type", "skin", "slim_arms", "pose", "equipment", "scale", "nameplate_visible", "show_marker",
                "show_armor", "model", "villager");
        String entityType = fields.optString("entity_type");
        NpcDefinition.Appearance appearance = new NpcDefinition.Appearance(
                entityType == null ? base.entityType() : entityType(entityType, fields.at("entity_type")),
                fields.optString("skin", base.skin()),
                fields.optBool("slim_arms", base.slimArms()),
                fields.optString("pose", base.pose()),
                fields.has("equipment") ? equipment(fields.get("equipment"), base.equipment(), fields.at("equipment")) : base.equipment(),
                (float) NpcParser.positive(fields, "scale", base.scale()),
                fields.optBool("nameplate_visible", base.nameplateVisible()),
                fields.optBool("show_marker", base.showMarker()),
                fields.optBool("show_armor", base.showArmor()),
                model(fields, base.model()),
                fields.has("villager") ? villager(fields.get("villager"), base.villager(), fields.at("villager")) : base.villager());
        fields.finish();
        return appearance;
    }

    private static TbId model(ContentFields fields, TbId base) throws ContentException {
        String text = fields.optString("model");
        if (text == null) {
            return base;
        }
        return text.trim().equals(NO_MODEL) ? null : JsonFields.parseId(text.trim(), fields.at("model"));
    }

    private static VillagerDress villager(JsonElement json, VillagerDress base, ParseContext ctx) throws ContentException {
        if (json.isJsonNull()) {
            return null;
        }
        ContentFields fields = ContentFields.of(json, ctx, "profession", "biome", "texture");
        String profession = fields.optString("profession");
        String biome = fields.optString("biome");
        String texture = fields.optString("texture");
        VillagerDress dress = new VillagerDress(
                profession != null ? vanillaId(profession, "profession", fields.at("profession")) : base == null ? null : base.profession(),
                biome != null ? vanillaId(biome, "biome", fields.at("biome")) : base == null ? null : base.biome(),
                texture != null ? texture(texture.trim(), fields.at("texture")) : base == null ? null : base.texture());
        fields.finish();
        return dress;
    }

    private static TbId texture(String text, ParseContext ctx) throws ContentException {
        return JsonFields.parseId(text.endsWith(PNG) ? text : text + PNG, ctx);
    }

    static TbId entityType(String text, ParseContext ctx) throws ContentException {
        return vanillaId(text, "entity type", ctx);
    }

    private static TbId vanillaId(String text, String what, ParseContext ctx) throws ContentException {
        TbId id = TbId.tryParse(text.trim(), "minecraft");
        if (id == null) {
            throw ctx.fail("Invalid " + what + " '" + text + "'");
        }
        return id;
    }

    private static Map<String, ItemStackSpec> equipment(JsonElement json, Map<String, ItemStackSpec> base, ParseContext ctx) throws ContentException {
        if (!json.isJsonObject()) {
            throw ctx.fail("\"equipment\" must map slots (" + String.join(", ", SLOTS) + ") to items");
        }
        Map<String, ItemStackSpec> result = new LinkedHashMap<>(base);
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            String slot = entry.getKey();
            ParseContext slotCtx = ctx.at(slot);
            if (!SLOTS.contains(slot)) {
                String suggestion = Suggestions.closest(slot, SLOTS);
                throw slotCtx.fail("Unknown equipment slot '" + slot + "'" + (suggestion == null ? "; expected one of " + SLOTS : " (did you mean '" + suggestion + "'?)"));
            }
            if (entry.getValue().isJsonNull()) {
                result.remove(slot);
            } else {
                result.put(slot, ItemParsing.stack(entry.getValue(), slotCtx));
            }
        }
        return result;
    }
}
