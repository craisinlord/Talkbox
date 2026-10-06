package com.craisinlord.talkbox.core.state.persist;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import com.craisinlord.talkbox.core.state.store.WorldState;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.OptionalLong;
import java.util.function.Consumer;

public final class WorldStateCodec {
    static final String BINDINGS = "bindings";
    static final String DIMENSION = "dimension";
    static final String X = "x";
    static final String Y = "y";
    static final String Z = "z";
    static final String NPC = "npc";

    private WorldStateCodec() {
    }

    public static JsonObject encode(WorldState state) {
        JsonObject json = new JsonObject();
        JsonArray bindings = new JsonArray();
        state.bindings().forEach((location, npc) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty(DIMENSION, location.dimension().toString());
            entry.addProperty(X, location.x());
            entry.addProperty(Y, location.y());
            entry.addProperty(Z, location.z());
            entry.addProperty(NPC, npc.toString());
            bindings.add(entry);
        });
        json.add(BINDINGS, bindings);
        SectionCodec.encodeInto(state.sections(), json);
        return json;
    }

    public static WorldState decode(JsonObject document, Consumer<String> issues) {
        WorldState state = new WorldState();
        PersistJson.array(document, BINDINGS, "", issues).ifPresent(array -> {
            for (int i = 0; i < array.size(); i++) {
                decodeBinding(array.get(i), state, BINDINGS + "[" + i + "]", issues);
            }
        });
        SectionCodec.decodeInto(document, state.sections(), issues);
        state.dirty().markClean();
        return state;
    }

    private static void decodeBinding(JsonElement element, WorldState state, String path, Consumer<String> issues) {
        if (!element.isJsonObject()) {
            issues.accept(path + " is not an object; ignored");
            return;
        }
        JsonObject json = element.getAsJsonObject();
        TbId dimension = PersistJson.string(json.get(DIMENSION)).map(text -> TbId.tryParse(text, "minecraft")).orElse(null);
        TbId npc = PersistJson.string(json.get(NPC)).map(text -> TbId.tryParse(text, TbId.DEFAULT_NAMESPACE)).orElse(null);
        OptionalLong x = PersistJson.integer(json.get(X));
        OptionalLong y = PersistJson.integer(json.get(Y));
        OptionalLong z = PersistJson.integer(json.get(Z));
        if (dimension == null || npc == null || x.isEmpty() || y.isEmpty() || z.isEmpty()) {
            issues.accept(path + " is not a valid block binding; ignored: " + json);
            return;
        }
        BlockLocation location = new BlockLocation(dimension,
                PersistJson.clampToInt(x.getAsLong()), PersistJson.clampToInt(y.getAsLong()), PersistJson.clampToInt(z.getAsLong()));
        state.bind(location, npc);
    }
}
