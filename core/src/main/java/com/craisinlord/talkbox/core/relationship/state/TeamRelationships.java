package com.craisinlord.talkbox.core.relationship.state;

import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TeamRelationships {
    public static final StateSection<TeamRelationships> SECTION =
            StateSection.of("team_relationships", TeamRelationships::new, TeamRelationships::decode, TeamRelationships::encode);

    private final Map<String, RelationshipState> teams = new LinkedHashMap<>();

    public RelationshipState of(String team) {
        return teams.computeIfAbsent(team, key -> new RelationshipState());
    }

    private static TeamRelationships decode(JsonObject json) {
        TeamRelationships result = new TeamRelationships();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (entry.getValue().isJsonObject()) {
                result.teams.put(entry.getKey(), RelationshipStateCodec.decode(entry.getValue().getAsJsonObject()));
            }
        }
        return result;
    }

    private static JsonObject encode(TeamRelationships relationships) {
        JsonObject json = new JsonObject();
        relationships.teams.forEach((team, state) -> {
            if (!state.isEmpty()) {
                json.add(team, RelationshipStateCodec.encode(state));
            }
        });
        return json;
    }
}
