package com.craisinlord.talkbox.core.relationship.state;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;

public final class RelationshipStateCodec {
    public static final int SCHEMA = 1;

    private static final String SCHEMA_FIELD = "schema";
    private static final String NPCS = "npcs";
    private static final String FACTIONS = "factions";
    private static final String VALUE = "v";
    private static final String GIFT_DAY = "gd";
    private static final String GIFT_DAY_COUNT = "gn";
    private static final String GIFT_WEEK = "gw";
    private static final String GIFT_WEEK_COUNT = "gwn";
    private static final String LAST_GIFT = "lg";
    private static final String CHANGED = "t";

    private RelationshipStateCodec() {}

    public static RelationshipState decode(JsonObject json) {
        RelationshipState state = new RelationshipState();
        JsonElement schema = json.get(SCHEMA_FIELD);
        if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
            throw new IllegalArgumentException("Relationship schema " + schema.getAsInt() + " is newer than " + SCHEMA);
        }
        JsonElement npcs = json.get(NPCS);
        if (npcs != null && npcs.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : npcs.getAsJsonObject().entrySet()) {
                if (!e.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject obj = e.getValue().getAsJsonObject();
                JsonElement value = obj.get(VALUE);
                JsonElement gift = obj.get(LAST_GIFT);
                state.restoreNpc(e.getKey(), new RelationshipState.NpcEntry(
                        value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsDouble() : null,
                        longOf(obj, GIFT_DAY, RelationshipState.NONE),
                        (int) longOf(obj, GIFT_DAY_COUNT, 0),
                        longOf(obj, GIFT_WEEK, RelationshipState.NONE),
                        (int) longOf(obj, GIFT_WEEK_COUNT, 0),
                        gift != null && gift.isJsonPrimitive() ? gift.getAsString() : null,
                        longOf(obj, CHANGED, 0)));
            }
        }
        JsonElement factions = json.get(FACTIONS);
        if (factions != null && factions.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : factions.getAsJsonObject().entrySet()) {
                if (!e.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject obj = e.getValue().getAsJsonObject();
                JsonElement value = obj.get(VALUE);
                if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
                    continue;
                }
                state.restoreFaction(e.getKey(), new RelationshipState.FactionEntry(value.getAsDouble(), longOf(obj, CHANGED, 0)));
            }
        }
        state.trimAll();
        return state;
    }

    public static JsonObject encode(RelationshipState state) {
        JsonObject json = new JsonObject();
        json.addProperty(SCHEMA_FIELD, SCHEMA);
        JsonObject npcs = new JsonObject();
        state.npcs().forEach((key, entry) -> {
            JsonObject obj = new JsonObject();
            if (entry.value() != null) {
                obj.addProperty(VALUE, entry.value());
            }
            if (entry.giftDayCount() > 0) {
                obj.addProperty(GIFT_DAY, entry.giftDay());
                obj.addProperty(GIFT_DAY_COUNT, entry.giftDayCount());
            }
            if (entry.giftWeekCount() > 0) {
                obj.addProperty(GIFT_WEEK, entry.giftWeek());
                obj.addProperty(GIFT_WEEK_COUNT, entry.giftWeekCount());
            }
            if (entry.lastGift() != null) {
                obj.addProperty(LAST_GIFT, entry.lastGift());
            }
            obj.addProperty(CHANGED, entry.changed());
            npcs.add(key, obj);
        });
        json.add(NPCS, npcs);
        JsonObject factions = new JsonObject();
        state.factions().forEach((key, entry) -> {
            JsonObject obj = new JsonObject();
            obj.addProperty(VALUE, entry.value());
            obj.addProperty(CHANGED, entry.changed());
            factions.add(key, obj);
        });
        json.add(FACTIONS, factions);
        return json;
    }

    private static long longOf(JsonObject obj, String key, long fallback) {
        JsonElement value = obj.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : fallback;
    }
}
