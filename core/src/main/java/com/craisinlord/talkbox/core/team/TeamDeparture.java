package com.craisinlord.talkbox.core.team;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.relationship.state.RelationshipState;
import com.craisinlord.talkbox.core.state.persist.ValueCodec;
import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record TeamDeparture(Copy variables, Copy relationships) {
    public static final TeamDeparture NONE = new TeamDeparture(Copy.NONE, Copy.NONE);
    public static final StateSection<TeamDeparture> SECTION =
            StateSection.of("team_left", () -> NONE, TeamDeparture::decode, TeamDeparture::encode);

    private static final String VARIABLES = "variables";
    private static final String RELATIONSHIPS = "relationships";
    private static final String TEAM = "team";
    private static final String VALUES = "values";
    private static final String NPC = "npc/";
    private static final String FACTION = "faction/";

    public record Copy(String team, Map<String, Value> values) {
        public static final Copy NONE = new Copy("", Map.of());

        public Copy {
            values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        }
    }

    public TeamDeparture withVariables(Copy copy) {
        return new TeamDeparture(copy, relationships);
    }

    public TeamDeparture withRelationships(Copy copy) {
        return new TeamDeparture(variables, copy);
    }

    public static Map<String, Value> valuesOf(RelationshipState state) {
        Map<String, Value> values = new LinkedHashMap<>();
        state.npcs().forEach((npc, entry) -> {
            if (entry.value() != null) {
                values.put(NPC + npc, Value.of(entry.value()));
            }
        });
        state.factions().forEach((faction, entry) -> values.put(FACTION + faction, Value.of(entry.value())));
        return values;
    }

    public static void dropUnchanged(RelationshipState state, Map<String, Value> known) {
        Map<String, Value> current = valuesOf(state);
        known.forEach((key, value) -> {
            if (!value.equals(current.get(key))) {
                return;
            }
            if (key.startsWith(NPC)) {
                TbId npc = TbId.tryParse(key.substring(NPC.length()), TbId.DEFAULT_NAMESPACE);
                if (npc != null) {
                    state.clearAffinity(npc);
                }
            } else if (key.startsWith(FACTION)) {
                TbId faction = TbId.tryParse(key.substring(FACTION.length()), TbId.DEFAULT_NAMESPACE);
                if (faction != null) {
                    state.removeFaction(faction);
                }
            }
        });
    }

    private static TeamDeparture decode(JsonObject json) {
        return new TeamDeparture(copy(json.get(VARIABLES)), copy(json.get(RELATIONSHIPS)));
    }

    private static JsonObject encode(TeamDeparture departure) {
        JsonObject json = new JsonObject();
        add(json, VARIABLES, departure.variables());
        add(json, RELATIONSHIPS, departure.relationships());
        return json;
    }

    private static Copy copy(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return Copy.NONE;
        }
        JsonObject json = element.getAsJsonObject();
        JsonElement team = json.get(TEAM);
        JsonElement stored = json.get(VALUES);
        if (team == null || !team.isJsonPrimitive() || stored == null || !stored.isJsonObject()) {
            return Copy.NONE;
        }
        Map<String, Value> values = new LinkedHashMap<>();
        stored.getAsJsonObject().entrySet().forEach(entry ->
                ValueCodec.decode(entry.getValue()).ifPresent(value -> values.put(entry.getKey(), value)));
        return new Copy(team.getAsString(), values);
    }

    private static void add(JsonObject json, String key, Copy copy) {
        if (copy.team().isEmpty()) {
            return;
        }
        JsonObject values = new JsonObject();
        copy.values().forEach((name, value) -> values.add(name, ValueCodec.encode(value)));
        JsonObject entry = new JsonObject();
        entry.addProperty(TEAM, copy.team());
        entry.add(VALUES, values);
        json.add(key, entry);
    }
}
