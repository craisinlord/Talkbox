package com.craisinlord.talkbox.core.gesture;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class GestureLibrary {
    public static final int MAX_GESTURES = 1024;
    public static final GestureLibrary EMPTY = new GestureLibrary(Map.of());

    private final Map<String, Gesture> byName;

    private GestureLibrary(Map<String, Gesture> byName) {
        this.byName = byName;
    }

    public static GestureLibrary load(Map<TbId, JsonObject> files, Map<TbId, JsonObject> animations, ContentProblems problems) {
        Map<String, Gesture> named = new LinkedHashMap<>();
        Map<String, Gesture> aliased = new LinkedHashMap<>();
        for (Map.Entry<TbId, JsonObject> entry : files.entrySet()) {
            TbId id = entry.getKey();
            if (named.size() >= MAX_GESTURES) {
                problems.error(id, "", "Talkbox loads at most " + MAX_GESTURES + " gestures");
                break;
            }
            try {
                String name = name(id);
                GestureParser.Parsed parsed = GestureParser.parse(id, entry.getValue(), animations, new ParseContext(id, "", problems));
                Gesture gesture = parsed.gesture().named(name);
                if (named.put(name, gesture) != null) {
                    problems.warning(id, "", "Another file already replaces the built-in gesture '" + name + "'");
                }
                for (TbId alias : parsed.aliases()) {
                    aliased.put(GestureCatalog.normalize(alias.toString()), gesture);
                }
            } catch (ContentException e) {
                problems.error(id, e.location(), e.rawMessage());
            } catch (RuntimeException e) {
                problems.error(id, "", "Unreadable gesture: " + e.getMessage());
            }
        }
        aliased.forEach((alias, gesture) -> {
            if (GestureCatalog.builtIn(alias).isEmpty()) {
                named.putIfAbsent(alias, gesture);
            }
        });
        return new GestureLibrary(Collections.unmodifiableMap(named));
    }

    private static String name(TbId id) throws ContentException {
        if (!id.namespace().equals(TbId.DEFAULT_NAMESPACE)) {
            return id.toString();
        }
        Gesture replaced = GestureCatalog.builtIn(id.path()).orElseThrow(() -> new ContentException("", "The namespace 'talkbox' only replaces built-in gestures ("
                + String.join(", ", GestureCatalog.names()) + "); put new ones into your own namespace"));
        return replaced.name();
    }

    public Optional<Gesture> find(String name) {
        String key = GestureCatalog.normalize(name);
        if (GestureCatalog.isClear(key)) {
            return Optional.empty();
        }
        Gesture own = byName.get(GestureCatalog.builtIn(key).map(Gesture::name).orElse(key));
        return own != null ? Optional.of(own) : GestureCatalog.find(key);
    }

    public Set<String> names() {
        return byName.keySet();
    }
}
