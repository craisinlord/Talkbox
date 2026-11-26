package com.craisinlord.talkbox.core.emote;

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

public final class EmoteLibrary {
    public static final int MAX_EMOTES = 1024;
    public static final EmoteLibrary EMPTY = new EmoteLibrary(Map.of());

    private final Map<String, EmoteCatalog.Style> byName;

    private EmoteLibrary(Map<String, EmoteCatalog.Style> byName) {
        this.byName = byName;
    }

    public static EmoteLibrary load(Map<TbId, JsonObject> files, ContentProblems problems) {
        Map<String, EmoteCatalog.Style> named = new LinkedHashMap<>();
        for (Map.Entry<TbId, JsonObject> entry : files.entrySet()) {
            TbId id = entry.getKey();
            if (named.size() >= MAX_EMOTES) {
                problems.error(id, "", "Talkbox loads at most " + MAX_EMOTES + " emotes");
                break;
            }
            try {
                String name = name(id);
                if (named.put(name, EmoteParser.parse(entry.getValue(), new ParseContext(id, "", problems))) != null) {
                    problems.warning(id, "", "Another file already replaces the built-in emote '" + name + "'");
                }
            } catch (ContentException e) {
                problems.error(id, e.location(), e.rawMessage());
            } catch (RuntimeException e) {
                problems.error(id, "", "Unreadable emote: " + e.getMessage());
            }
        }
        return new EmoteLibrary(Collections.unmodifiableMap(named));
    }

    private static String name(TbId id) throws ContentException {
        if (!id.namespace().equals(TbId.DEFAULT_NAMESPACE)) {
            return id.toString();
        }
        return EmoteCatalog.mainName(id.path()).orElseThrow(() -> new ContentException("",
                "The namespace 'talkbox' only replaces built-in emotes; put new ones into your own namespace"));
    }

    public Optional<EmoteCatalog.Style> find(String name) {
        String key = EmoteCatalog.normalize(name);
        if (EmoteCatalog.isClear(key)) {
            return Optional.empty();
        }
        EmoteCatalog.Style own = byName.get(EmoteCatalog.mainName(key).orElse(key));
        return own != null ? Optional.of(own) : EmoteCatalog.style(name);
    }

    public Set<String> names() {
        return byName.keySet();
    }
}
