package com.craisinlord.talkbox.core.village;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class PlayerVillages {
    public static final String SECTION_KEY = "villages";
    public static final StateSection<PlayerVillages> SECTION = StateSection.of(SECTION_KEY, PlayerVillages::new, PlayerVillages::decode,
            PlayerVillages::encode);

    private static final String LAST = "last";
    private static final String VISITED = "visited";
    private static final String QUESTS = "quests";

    private Village last;
    private final Map<TbId, Village> visited = new LinkedHashMap<>();
    private final Map<TbId, Village> quests = new LinkedHashMap<>();

    public Optional<Village> last() {
        return Optional.ofNullable(last);
    }

    public Optional<Village> visited(TbId structure) {
        return Optional.ofNullable(visited.get(structure));
    }

    public Optional<Village> quest(TbId quest) {
        return Optional.ofNullable(quests.get(quest));
    }

    public boolean visit(Village village) {
        if (village.equals(last)) {
            return false;
        }
        last = village;
        visited.put(village.structure(), village);
        return true;
    }

    public void bind(TbId quest, Village villageOrNull) {
        if (villageOrNull == null) {
            quests.remove(quest);
        } else {
            quests.put(quest, villageOrNull);
        }
    }

    public JsonObject encode() {
        JsonObject json = new JsonObject();
        if (last != null) {
            json.addProperty(LAST, last.key());
        }
        json.add(VISITED, encode(visited));
        json.add(QUESTS, encode(quests));
        return json;
    }

    private static JsonObject encode(Map<TbId, Village> villages) {
        JsonObject json = new JsonObject();
        villages.forEach((id, village) -> json.addProperty(id.toString(), village.key()));
        return json;
    }

    public static PlayerVillages decode(JsonObject json) {
        PlayerVillages villages = new PlayerVillages();
        if (json.has(LAST)) {
            villages.last = Village.parse(json.get(LAST).getAsString()).orElse(null);
        }
        decode(json, VISITED, villages.visited);
        decode(json, QUESTS, villages.quests);
        return villages;
    }

    private static void decode(JsonObject json, String key, Map<TbId, Village> into) {
        if (!json.has(key)) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject(key).entrySet()) {
            TbId id = TbId.tryParse(entry.getKey(), TbId.DEFAULT_NAMESPACE);
            if (id != null) {
                Village.parse(entry.getValue().getAsString()).ifPresent(village -> into.put(id, village));
            }
        }
    }
}
