package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class LoadMemo {
    public static final LoadMemo NONE = new LoadMemo(false);

    record Read(String text, JsonObject tree, ContentProblems problems) {}

    record Parsed(Object value, ContentProblems problems) {}

    private record Made(JsonElement tree, Object value) {}

    private final boolean keeps;
    private final Map<ContentKey, Read> reads = new ConcurrentHashMap<>();
    private final Map<Class<?>, Map<ContentKey, Made>> made = new ConcurrentHashMap<>();

    public LoadMemo() {
        this(true);
    }

    private LoadMemo(boolean keeps) {
        this.keeps = keeps;
    }

    boolean keeps() {
        return keeps;
    }

    Read read(ContentKey key, String text, Supplier<Read> reader) {
        Read known = reads.get(key);
        if (known != null && known.text().equals(text)) {
            return known;
        }
        Read read = reader.get();
        if (keeps) {
            reads.put(key, read);
        }
        return read;
    }

    public <T> T of(Class<T> type, ContentKey key, JsonElement tree, Supplier<T> maker) {
        if (!keeps) {
            return maker.get();
        }
        Map<ContentKey, Made> known = made.computeIfAbsent(type, name -> new ConcurrentHashMap<>());
        Made found = known.get(key);
        if (found == null || found.tree() != tree) {
            found = new Made(tree, maker.get());
            known.put(key, found);
        }
        return type.cast(found.value());
    }

    void keepOnly(Set<ContentKey> files, Set<ContentKey> trees) {
        reads.keySet().retainAll(files);
        made.values().forEach(each -> each.keySet().retainAll(trees));
    }
}
