package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import java.util.List;
import java.util.Locale;

public final class ScenePose {
    public static final String STAND = "stand";
    public static final String SIT = "sit";
    public static final List<String> NAMES = List.of(STAND, SIT, "lean", "arms_crossed", "kneel", "sleep");

    private ScenePose() {}

    public static boolean holdsStill(String pose) {
        return pose != null && !STAND.equals(pose);
    }

    static String read(JsonFields f, String key) throws ContentException {
        String value = f.requireString(key).trim().toLowerCase(Locale.ROOT);
        if (!NAMES.contains(value)) {
            throw f.at(key).fail("Expected one of " + String.join(", ", NAMES));
        }
        return value;
    }
}
