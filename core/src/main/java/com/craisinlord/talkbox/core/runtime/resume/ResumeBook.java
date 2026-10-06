package com.craisinlord.talkbox.core.runtime.resume;

import com.craisinlord.talkbox.core.state.store.StateSection;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public final class ResumeBook {
    public static final String SECTION_KEY = "resume";
    public static final int MAX_POINTS = 128;
    public static final StateSection<ResumeBook> SECTION =
            StateSection.of(SECTION_KEY, ResumeBook::new, ResumeBookCodec::decode, ResumeBookCodec::encode);

    private final Map<String, ResumePoint> points = new LinkedHashMap<>();

    public Optional<ResumePoint> find(String key) {
        return Optional.ofNullable(points.get(key));
    }

    public void save(ResumePoint point) {
        points.remove(point.key());
        points.put(point.key(), point);
        Iterator<String> oldest = points.keySet().iterator();
        while (points.size() > MAX_POINTS) {
            oldest.next();
            oldest.remove();
        }
    }

    public boolean clear(String key) {
        return points.remove(key) != null;
    }

    public int clear(Predicate<ResumePoint> filter) {
        int before = points.size();
        points.values().removeIf(filter);
        return before - points.size();
    }

    public Collection<ResumePoint> points() {
        return List.copyOf(points.values());
    }

    public boolean isEmpty() {
        return points.isEmpty();
    }
}
