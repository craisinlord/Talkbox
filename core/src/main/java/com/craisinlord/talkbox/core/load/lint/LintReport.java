package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.load.ContentKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class LintReport {
    private final Map<ContentKey, ContentProblems> byKey = new TreeMap<>();

    public synchronized LintSink sink(ContentKey key) {
        return new LintSink(key.id(), problems(key));
    }

    public synchronized ContentProblems problems(ContentKey key) {
        return byKey.computeIfAbsent(key, k -> new ContentProblems().of(k.category()));
    }

    public synchronized Set<ContentKey> keys() {
        return Collections.unmodifiableSet(new TreeSet<>(byKey.keySet()));
    }

    public synchronized Set<ContentKey> failing() {
        Set<ContentKey> result = new TreeSet<>();
        byKey.forEach((key, problems) -> {
            if (problems.hasErrors()) {
                result.add(key);
            }
        });
        return result;
    }

    public synchronized List<ContentProblems.Problem> all() {
        List<ContentProblems.Problem> result = new ArrayList<>();
        byKey.values().forEach(problems -> result.addAll(problems.all()));
        return result;
    }

    public synchronized void copyTo(ContentKey key, ContentProblems target) {
        ContentProblems source = byKey.get(key);
        if (source != null) {
            target.addAll(source);
        }
    }
}
