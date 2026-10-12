package com.craisinlord.talkbox.core.markup;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public final class MarkupTags {
    private static final Map<String, TagSpec> TAGS = new ConcurrentHashMap<>();
    private static volatile Set<String> substitutionTags;

    static {
        for (TagSpec spec : BuiltinMarkupTags.specs()) {
            register(spec);
        }
    }

    private MarkupTags() {
    }

    public static TagSpec register(TagSpec spec) {
        Objects.requireNonNull(spec, "spec");
        TagSpec previous = TAGS.putIfAbsent(spec.name(), spec);
        if (previous != null) {
            throw new IllegalStateException("Markup tag [" + spec.name() + "] is already registered");
        }
        forgetSubstitutionTags();
        return spec;
    }

    public static Optional<TagSpec> find(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(TAGS.get(name.toLowerCase(Locale.ROOT)));
    }

    public static boolean isRegistered(String name) {
        return find(name).isPresent();
    }

    public static Set<String> names() {
        return Collections.unmodifiableSet(new TreeSet<>(TAGS.keySet()));
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static Runnable snapshot() {
            Map<String, TagSpec> saved = Map.copyOf(TAGS);
            return () -> {
                TAGS.clear();
                TAGS.putAll(saved);
                forgetSubstitutionTags();
            };
        }
    }

    public static Set<String> substitutionTags() {
        Set<String> known = substitutionTags;
        if (known != null) {
            return known;
        }
        synchronized (MarkupTags.class) {
            if (substitutionTags == null) {
                Set<String> names = new TreeSet<>();
                for (TagSpec spec : TAGS.values()) {
                    if (spec.substitution()) {
                        names.add(spec.name());
                    }
                }
                substitutionTags = Collections.unmodifiableSet(names);
            }
            return substitutionTags;
        }
    }

    private static synchronized void forgetSubstitutionTags() {
        substitutionTags = null;
    }
}
