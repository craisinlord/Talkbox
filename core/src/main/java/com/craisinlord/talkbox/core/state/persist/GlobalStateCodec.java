package com.craisinlord.talkbox.core.state.persist;

import com.craisinlord.talkbox.core.state.store.GlobalState;
import com.google.gson.JsonObject;
import java.util.function.Consumer;

public final class GlobalStateCodec {
    static final String VARIABLES = "variables";

    private GlobalStateCodec() {
    }

    public static JsonObject encode(GlobalState state) {
        JsonObject json = new JsonObject();
        json.add(VARIABLES, ValueCodec.encodeVariables(state.variables()));
        SectionCodec.encodeInto(state.sections(), json);
        return json;
    }

    public static GlobalState decode(JsonObject document, Consumer<String> issues) {
        GlobalState state = new GlobalState();
        PersistJson.object(document, VARIABLES, "", issues)
                .ifPresent(json -> ValueCodec.decodeVariables(json, state.variables(), VARIABLES + ".", issues));
        SectionCodec.decodeInto(document, state.sections(), issues);
        state.dirty().markClean();
        return state;
    }
}
