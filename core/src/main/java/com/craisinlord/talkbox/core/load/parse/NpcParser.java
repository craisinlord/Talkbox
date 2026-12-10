package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.ability.load.AbilityParser;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.load.BehaviorParser;
import com.craisinlord.talkbox.core.behavior.load.RespawnParser;
import com.craisinlord.talkbox.core.combat.load.CombatLint;
import com.craisinlord.talkbox.core.combat.load.CombatParser;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.relationship.load.NpcRelationshipParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;

public final class NpcParser {
    private static final String[] FIELDS = {
        ContentFields.SCHEMA, FormatChain.FIELD, "name", "title", "unknown_name", "name_known", "speaker", "dialogue", "barks",
        "behavior", "appearance", "variants", "visible_to", "auto_bind", "relationship", CombatParser.KEY, AbilityParser.MOUNT, AbilityParser.PET,
        AbilityParser.CURIOS, AbilityParser.BACKPACK
    };

    private final LogicReader logic;

    public NpcParser(LogicReader logic) {
        this.logic = logic;
    }

    public NpcDefinition parse(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        TextSource unknownName = fields.optText("unknown_name");
        if (unknownName != null && !fields.has("name_known")) {
            fields.at("unknown_name").warn("\"unknown_name\" is never shown without a \"name_known\" condition");
        }
        if (fields.has("name_known") && unknownName == null) {
            fields.at("name_known").warn("\"name_known\" has no effect without \"unknown_name\"");
        }
        NpcDefinition.Appearance appearance = fields.has("appearance")
                ? AppearanceParser.parse(fields.get("appearance"), NpcDefinition.Appearance.DEFAULT, fields.at("appearance"))
                : NpcDefinition.Appearance.DEFAULT;
        ParsedBehavior parsed = fields.has("behavior") ? behavior(fields.get("behavior"), fields.at("behavior")) : null;
        NpcDefinition npc = new NpcDefinition(
                ctx.file(),
                fields.optInt(FormatChain.FIELD, FormatChain.FIRST_FORMAT),
                fields.requireText("name"),
                fields.optText("title"),
                unknownName,
                fields.has("name_known") ? fields.condition("name_known", logic) : null,
                fields.optId("speaker"),
                fields.optId("dialogue"),
                fields.optId("barks"),
                parsed == null ? NpcDefinition.Behavior.DEFAULT : parsed.behavior(),
                appearance,
                fields.has("variants") ? variants(fields.get("variants"), appearance, fields.at("variants")) : List.of(),
                fields.has("visible_to") ? fields.condition("visible_to", logic) : null,
                fields.has("auto_bind") ? autoBind(fields.get("auto_bind"), fields.at("auto_bind")) : null,
                parsed == null ? null : parsed.plan(),
                fields.has("relationship") ? NpcRelationshipParser.parse(fields.get("relationship"), fields.at("relationship")) : null,
                fields.has(CombatParser.KEY) ? CombatParser.parse(fields.get(CombatParser.KEY), fields.at(CombatParser.KEY), logic) : null,
                AbilityParser.npc(fields));
        CombatLint.checkNpc(npc, fields.at(CombatParser.KEY));
        fields.finish();
        return npc;
    }

    private record ParsedBehavior(NpcDefinition.Behavior behavior, BehaviorPlan plan) {}

    private ParsedBehavior behavior(JsonElement json, ParseContext ctx) throws ContentException {
        NpcDefinition.Behavior d = NpcDefinition.Behavior.DEFAULT;
        List<String> known = new ArrayList<>(List.of("invulnerable", "persistent", "freeze_ai_while_talking", "look_at_player",
                "interaction_range", "idle", "wander_radius", "proximity_trigger_range", "proximity_dialogue",
                "damage_multiplier", "can_die", RespawnParser.KEY));
        known.addAll(BehaviorParser.KEYS);
        ContentFields fields = ContentFields.of(json, ctx, known.toArray(new String[0]));
        NpcDefinition.Behavior behavior = new NpcDefinition.Behavior(
                fields.optBool("invulnerable", d.invulnerable()),
                fields.optBool("persistent", d.persistent()),
                fields.optBool("freeze_ai_while_talking", d.freezeAiWhileTalking()),
                fields.optBool("look_at_player", d.lookAtPlayer()),
                positive(fields, "interaction_range", d.interactionRange()),
                fields.optString("idle", d.idle()),
                nonNegative(fields, "wander_radius", d.wanderRadius()),
                nonNegative(fields, "proximity_trigger_range", d.proximityTriggerRange()),
                fields.optId("proximity_dialogue"),
                nonNegative(fields, "damage_multiplier", d.damageMultiplier()),
                fields.optBool("can_die", d.canDie()),
                fields.has(RespawnParser.KEY) ? RespawnParser.parse(fields.get(RespawnParser.KEY), logic, fields.at(RespawnParser.KEY)) : null);
        for (String key : List.of("damage_multiplier", "can_die")) {
            if (behavior.invulnerable() && fields.has(key)) {
                fields.at(key).warn("\"" + key + "\" has no effect while the NPC is invulnerable; add \"invulnerable\": false");
            }
        }
        if (behavior.respawn() != null && (behavior.invulnerable() || !behavior.canDie())) {
            fields.at(RespawnParser.KEY).warn("\"respawn\" has no effect on an NPC that cannot die; "
                    + (behavior.invulnerable() ? "add \"invulnerable\": false" : "remove \"can_die\": false"));
        }
        if (behavior.proximityDialogue() != null && behavior.proximityTriggerRange() <= 0) {
            fields.at("proximity_dialogue").warn("\"proximity_dialogue\" needs a \"proximity_trigger_range\" above 0");
        }
        BehaviorPlan plan = new BehaviorParser(logic).parse(fields.json(), behavior, ctx);
        fields.finish();
        return new ParsedBehavior(behavior, plan);
    }

    private List<NpcDefinition.Variant> variants(JsonElement json, NpcDefinition.Appearance base, ParseContext ctx) throws ContentException {
        if (!json.isJsonArray()) {
            throw ctx.fail("\"variants\" must be a list");
        }
        JsonArray array = json.getAsJsonArray();
        List<NpcDefinition.Variant> variants = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            ContentFields fields = ContentFields.of(array.get(i), ctx.at(i), "id", "when", "priority", "name", "title", "dialogue", "appearance");
            fields.require("when");
            variants.add(new NpcDefinition.Variant(
                    Keys.keyOrIndex(fields, "id", i),
                    fields.condition("when", logic),
                    fields.optInt("priority", 0),
                    fields.optText("name"),
                    fields.optText("title"),
                    fields.optId("dialogue"),
                    fields.has("appearance") ? AppearanceParser.parse(fields.get("appearance"), base, fields.at("appearance")) : null));
            fields.finish();
        }
        return variants;
    }

    private static NpcDefinition.AutoBind autoBind(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "entity_type", "tag", "name");
        TbId entityType = AppearanceParser.entityType(fields.requireString("entity_type"), fields.at("entity_type"));
        NpcDefinition.AutoBind autoBind = new NpcDefinition.AutoBind(entityType, fields.optString("tag"), fields.optString("name"));
        if (autoBind.tag() == null && autoBind.name() == null) {
            fields.ctx().warn("\"auto_bind\" without \"tag\" or \"name\" binds every " + entityType);
        }
        fields.finish();
        return autoBind;
    }

    static double positive(ContentFields fields, String key, double fallback) throws ContentException {
        double value = fields.optDouble(key, fallback);
        if (value <= 0) {
            throw fields.at(key).fail("Must be greater than 0");
        }
        return value;
    }

    static double nonNegative(ContentFields fields, String key, double fallback) throws ContentException {
        double value = fields.optDouble(key, fallback);
        if (value < 0) {
            throw fields.at(key).fail("Must be 0 or more");
        }
        return value;
    }
}
