package com.craisinlord.talkbox.core.state.persist;

import com.craisinlord.talkbox.core.state.store.SectionStore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.function.Consumer;

public final class SectionCodec {
    public static final String SECTIONS_KEY = "sections";
    public static final String QUARANTINED_KEY = "quarantinedSections";

    private SectionCodec() {
    }

    public static void encodeInto(SectionStore sections, JsonObject target) {
        JsonObject encoded = new JsonObject();
        sections.encodeAll().forEach(encoded::add);
        target.add(SECTIONS_KEY, encoded);
        Map<String, JsonObject> quarantined = sections.encodeQuarantined();
        if (!quarantined.isEmpty()) {
            JsonObject bad = new JsonObject();
            quarantined.forEach(bad::add);
            target.add(QUARANTINED_KEY, bad);
        }
    }

    public static void decodeInto(JsonObject document, SectionStore target, Consumer<String> issues) {
        PersistJson.object(document, SECTIONS_KEY, "", issues).ifPresent(json -> {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                if (entry.getValue().isJsonObject()) {
                    target.restoreRaw(entry.getKey(), entry.getValue().getAsJsonObject());
                } else {
                    issues.accept(SECTIONS_KEY + "." + entry.getKey() + " is not an object; kept as quarantined");
                    target.restoreQuarantined(entry.getKey(), wrap(entry.getValue()));
                }
            }
        });
        PersistJson.object(document, QUARANTINED_KEY, "", issues).ifPresent(json -> {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                target.restoreQuarantined(entry.getKey(), entry.getValue().isJsonObject() ? entry.getValue().getAsJsonObject() : wrap(entry.getValue()));
            }
        });
    }

    private static JsonObject wrap(JsonElement element) {
        JsonObject wrapper = new JsonObject();
        wrapper.add("value", element);
        return wrapper;
    }
}
