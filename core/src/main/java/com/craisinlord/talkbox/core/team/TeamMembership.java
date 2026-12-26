package com.craisinlord.talkbox.core.team;

import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record TeamMembership(String variables, String relationships) {
    public static final TeamMembership NONE = new TeamMembership("", "");
    public static final StateSection<TeamMembership> SECTION =
            StateSection.of("team", () -> NONE, TeamMembership::decode, TeamMembership::encode);

    private static final String VARIABLES = "variables";
    private static final String RELATIONSHIPS = "relationships";

    public TeamMembership {
        variables = variables == null ? "" : variables;
        relationships = relationships == null ? "" : relationships;
    }

    private static TeamMembership decode(JsonObject json) {
        return new TeamMembership(text(json, VARIABLES), text(json, RELATIONSHIPS));
    }

    private static JsonObject encode(TeamMembership membership) {
        JsonObject json = new JsonObject();
        json.addProperty(VARIABLES, membership.variables());
        json.addProperty(RELATIONSHIPS, membership.relationships());
        return json;
    }

    private static String text(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }
}
