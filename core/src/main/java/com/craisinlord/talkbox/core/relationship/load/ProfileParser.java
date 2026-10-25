package com.craisinlord.talkbox.core.relationship.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import com.craisinlord.talkbox.core.relationship.GiftRules;
import com.craisinlord.talkbox.core.relationship.Notify;
import com.craisinlord.talkbox.core.relationship.RelationshipProfile;
import com.craisinlord.talkbox.core.relationship.Tier;
import com.craisinlord.talkbox.core.relationship.TierSet;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ProfileParser {
    public static final int MAX_TIERS = 32;
    public static final double MAX_RANGE = 1_000_000;
    private static final String[] FIELDS = {JsonFields.SCHEMA, FormatChain.FIELD, "min", "max", "start", "tiers", "gifts", "notify", "journal"};
    private static final String[] TIER_FIELDS = {"id", "name", "from"};
    private static final String[] GIFT_FIELDS = {"per_day", "per_week", "values"};

    private ProfileParser() {}

    public static RelationshipProfile parse(TbId id, JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, FIELDS);
        RelationshipProfile d = RelationshipProfile.DEFAULT;
        double min = bounded(fields, "min", d.min());
        double max = bounded(fields, "max", d.max());
        if (!(min < max)) {
            throw fields.ctx().fail("\"min\" (" + min + ") must be below \"max\" (" + max + ")");
        }
        double start = fields.optDouble("start", Math.max(min, Math.min(max, d.start())));
        if (start < min || start > max) {
            throw fields.at("start").fail("\"start\" (" + start + ") must be within " + min + ".." + max);
        }
        TierSet tiers = fields.has("tiers") ? tiers(fields.get("tiers"), fields.at("tiers")) : TierSet.DEFAULT;
        checkTierRange(tiers, min, max, fields.at("tiers"));
        GiftRules gifts = fields.has("gifts") ? gifts(fields.get("gifts"), fields.at("gifts")) : d.gifts();
        Notify notify = d.notifyMode();
        if (fields.has("notify")) {
            String name = fields.requireString("notify");
            notify = Notify.byName(name).orElseThrow(() -> fields.at("notify").fail("Unknown notify '" + name + "'; expected none, tier or always"));
        }
        RelationshipProfile profile = new RelationshipProfile(id, min, max, start, tiers, gifts, notify, fields.optBool("journal", d.journal()));
        fields.finish();
        return profile;
    }

    public static TierSet tiers(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        if (array.isEmpty()) {
            throw ctx.fail("\"tiers\" needs at least one tier");
        }
        if (array.size() > MAX_TIERS) {
            throw ctx.fail("At most " + MAX_TIERS + " tiers are allowed");
        }
        List<Tier> tiers = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        double previous = Double.NEGATIVE_INFINITY;
        boolean sorted = true;
        for (int i = 0; i < array.size(); i++) {
            ContentFields tier = ContentFields.of(array.get(i), ctx.at(i), TIER_FIELDS);
            String id = JsonFields.asToken(tier.require("id"), tier.at("id"));
            if (!ids.add(id)) {
                throw tier.at("id").fail("Duplicate tier id '" + id + "'");
            }
            double from = JsonFields.asNumber(tier.require("from"), tier.at("from"));
            if (!Double.isFinite(from)) {
                throw tier.at("from").fail("Expected a finite number");
            }
            if (from < previous) {
                sorted = false;
            }
            previous = Math.max(previous, from);
            TextSource name = tier.has("name") ? tier.requireText("name") : TextSource.literal(id);
            tiers.add(new Tier(id, name, from));
            tier.finish();
        }
        if (!sorted) {
            ctx.warn("Tiers are not in ascending \"from\" order; they were sorted");
        }
        return new TierSet(tiers);
    }

    public static void checkTierRange(TierSet tiers, double min, double max, ParseContext ctx) {
        if (tiers.isEmpty()) {
            return;
        }
        for (Tier tier : tiers.tiers()) {
            if (tier.from() < min || tier.from() > max) {
                ctx.warn("Tier '" + tier.id() + "' starts at " + tier.from() + ", outside the range " + min + ".." + max);
            }
        }
        if (tiers.get(0).from() > min) {
            ctx.warn("The first tier '" + tiers.get(0).id() + "' starts above the minimum " + min + "; lower values still count as that tier");
        }
    }

    static GiftRules gifts(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, GIFT_FIELDS);
        GiftRules d = GiftRules.DEFAULT;
        int perDay = fields.has("per_day") ? JsonFields.asInt(fields.get("per_day"), 0, fields.at("per_day")) : d.perDay();
        int perWeek = fields.has("per_week") ? JsonFields.asInt(fields.get("per_week"), 0, fields.at("per_week")) : d.perWeek();
        Map<GiftCategory, Double> values = fields.has("values") ? values(fields.get("values"), fields.at("values")) : Map.of();
        fields.finish();
        return new GiftRules(perDay, perWeek, d.values()).withValues(values);
    }

    static Map<GiftCategory, Double> values(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        Map<GiftCategory, Double> values = new EnumMap<>(GiftCategory.class);
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            GiftCategory category = GiftCategory.byName(entry.getKey()).orElse(null);
            if (category == null || category == GiftCategory.REFUSED) {
                ctx.at(entry.getKey()).warn("Unknown gift category '" + entry.getKey() + "'; expected loved, liked, neutral, disliked or hated");
                continue;
            }
            double value = JsonFields.asNumber(entry.getValue(), ctx.at(entry.getKey()));
            if (!Double.isFinite(value)) {
                throw ctx.at(entry.getKey()).fail("Expected a finite number");
            }
            values.put(category, value);
        }
        return values;
    }

    private static double bounded(ContentFields fields, String key, double fallback) throws ContentException {
        double value = fields.optDouble(key, fallback);
        if (!Double.isFinite(value) || Math.abs(value) > MAX_RANGE) {
            throw fields.at(key).fail("\"" + key + "\" must be a number within -" + (long) MAX_RANGE + ".." + (long) MAX_RANGE);
        }
        return value;
    }
}
