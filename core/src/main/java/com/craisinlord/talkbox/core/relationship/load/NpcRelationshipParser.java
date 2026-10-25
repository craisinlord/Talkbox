package com.craisinlord.talkbox.core.relationship.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import com.craisinlord.talkbox.core.relationship.GiftOverride;
import com.craisinlord.talkbox.core.relationship.GiftTable;
import com.craisinlord.talkbox.core.relationship.Membership;
import com.craisinlord.talkbox.core.relationship.NpcRelationship;
import com.craisinlord.talkbox.core.relationship.TierSet;
import com.craisinlord.talkbox.core.trigger.IdMatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcRelationshipParser {
    public static final String MINECRAFT = "minecraft";
    public static final int MAX_FACTIONS = 16;
    public static final int MAX_GIFT_ENTRIES = 128;
    private static final String[] FIELDS = {"profile", "start", "tiers", "factions", "gifts", "journal"};
    private static final String[] GIFT_FIELDS = {"loved", "liked", "disliked", "hated", "refused", "values", "per_day", "per_week"};
    private static final List<GiftCategory> LISTED = List.of(GiftCategory.LOVED, GiftCategory.LIKED, GiftCategory.DISLIKED,
            GiftCategory.HATED, GiftCategory.REFUSED);

    private NpcRelationshipParser() {}

    public static NpcRelationship parse(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        TbId profile = fields.has("profile") ? JsonFields.parseId(fields.requireString("profile"), ctx.defaultNamespace(), fields.at("profile")) : null;
        Double start = null;
        if (fields.has("start")) {
            start = JsonFields.asNumber(fields.get("start"), fields.at("start"));
            if (!Double.isFinite(start)) {
                throw fields.at("start").fail("Expected a finite number");
            }
        }
        TierSet tiers = fields.has("tiers") ? ProfileParser.tiers(fields.get("tiers"), fields.at("tiers")) : null;
        List<Membership> memberships = fields.has("factions") ? memberships(fields.get("factions"), fields.at("factions")) : List.of();
        GiftTable table = GiftTable.EMPTY;
        GiftOverride override = GiftOverride.NONE;
        if (fields.has("gifts")) {
            ContentFields gifts = ContentFields.of(fields.get("gifts"), fields.at("gifts"), GIFT_FIELDS);
            table = table(gifts);
            Integer perDay = gifts.has("per_day") ? JsonFields.asInt(gifts.get("per_day"), 0, gifts.at("per_day")) : null;
            Integer perWeek = gifts.has("per_week") ? JsonFields.asInt(gifts.get("per_week"), 0, gifts.at("per_week")) : null;
            Map<GiftCategory, Double> values = gifts.has("values") ? ProfileParser.values(gifts.get("values"), gifts.at("values")) : Map.of();
            override = new GiftOverride(perDay, perWeek, values);
            gifts.finish();
        }
        Boolean journal = fields.has("journal") ? fields.optBool("journal", true) : null;
        NpcRelationship relationship = new NpcRelationship(profile, start, tiers, memberships, table, override, journal);
        fields.finish();
        return relationship;
    }

    private static List<Membership> memberships(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        if (array.size() > MAX_FACTIONS) {
            throw ctx.fail("An NPC can belong to at most " + MAX_FACTIONS + " factions");
        }
        List<Membership> memberships = new ArrayList<>();
        Set<TbId> seen = new HashSet<>();
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at(i);
            JsonElement element = array.get(i);
            Membership membership;
            if (JsonFields.isString(element)) {
                membership = new Membership(JsonFields.parseId(element.getAsString(), ctx.defaultNamespace(), at), 1.0);
            } else {
                ContentFields entry = ContentFields.of(element, at, "faction", "weight");
                double weight = entry.optDouble("weight", 1.0);
                if (!Double.isFinite(weight)) {
                    throw entry.at("weight").fail("Expected a finite number");
                }
                membership = new Membership(JsonFields.parseId(entry.requireString("faction"), ctx.defaultNamespace(), entry.at("faction")), weight);
                entry.finish();
            }
            if (!seen.add(membership.faction())) {
                at.warn("Faction '" + membership.faction() + "' is listed twice; only the first entry counts");
                continue;
            }
            memberships.add(membership);
        }
        return memberships;
    }

    private static GiftTable table(ContentFields gifts) throws ContentException {
        Map<GiftCategory, List<IdMatcher>> matchers = new EnumMap<>(GiftCategory.class);
        Map<String, GiftCategory> owners = new HashMap<>();
        int total = 0;
        for (GiftCategory category : LISTED) {
            if (!gifts.has(category.id())) {
                continue;
            }
            ParseContext at = gifts.at(category.id());
            JsonArray array = JsonFields.array(gifts.get(category.id()), at);
            List<IdMatcher> list = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                String text = JsonFields.asToken(array.get(i), at.at(i));
                IdMatcher matcher;
                try {
                    matcher = IdMatcher.parse(text, MINECRAFT);
                } catch (IllegalArgumentException e) {
                    throw at.at(i).fail("Invalid item id '" + text + "' (use an item id or #tag)");
                }
                GiftCategory previous = owners.putIfAbsent(matcher.toString(), category);
                if (previous != null && previous != category) {
                    at.at(i).warn("'" + matcher + "' is also listed as " + previous.id());
                }
                list.add(matcher);
                if (++total > MAX_GIFT_ENTRIES) {
                    throw gifts.ctx().fail("A gift table can list at most " + MAX_GIFT_ENTRIES + " items and tags");
                }
            }
            matchers.put(category, list);
        }
        return new GiftTable(matchers);
    }
}
