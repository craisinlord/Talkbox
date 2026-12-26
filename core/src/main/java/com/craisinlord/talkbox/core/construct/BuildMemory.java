package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class BuildMemory {
    public static final String SECTION_KEY = "builds";
    public static final int SCHEMA = 1;
    public static final StateSection<BuildMemory> SECTION = StateSection.of(SECTION_KEY, BuildMemory::new, BuildMemory::decode, BuildMemory::encode);

    private static final String SCHEMA_FIELD = "schema";
    private static final String JOBS = "jobs";

    private final Map<String, BuildJob> jobs = new LinkedHashMap<>();

    public Optional<BuildJob> job(String key) {
        return Optional.ofNullable(jobs.get(key));
    }

    public Collection<BuildJob> jobs() {
        return Collections.unmodifiableCollection(jobs.values());
    }

    public void put(BuildJob job) {
        jobs.put(job.key(), job);
    }

    public void remove(String key) {
        jobs.remove(key);
    }

    public JsonObject encode() {
        JsonObject json = new JsonObject();
        json.addProperty(SCHEMA_FIELD, SCHEMA);
        JsonArray list = new JsonArray();
        jobs.values().forEach(job -> list.add(job.encode()));
        json.add(JOBS, list);
        return json;
    }

    public static BuildMemory decode(JsonObject json) {
        BuildMemory memory = new BuildMemory();
        if (json.has(JOBS)) {
            for (JsonElement element : json.getAsJsonArray(JOBS)) {
                memory.put(BuildJob.decode(element.getAsJsonObject()));
            }
        }
        return memory;
    }
}
