package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;

public final class Integrations {
    public static final Integrations GLOBAL = new Integrations();

    public enum State { ACTIVE, ABSENT, FAILED }

    public record Descriptor(String id, String displayName, List<String> modIds, String className) {
        public Descriptor {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(displayName, "displayName");
            modIds = List.copyOf(modIds);
            Objects.requireNonNull(className, "className");
            if (modIds.isEmpty()) {
                throw new IllegalArgumentException("An integration needs at least one mod id");
            }
        }

        public static Descriptor of(String id, String displayName, String modId, String className) {
            return new Descriptor(id, displayName, List.of(modId), className);
        }
    }

    public record Status(Descriptor descriptor, State state, String detail) {
        public String describe() {
            String base = descriptor.displayName() + ": " + state.name().toLowerCase(Locale.ROOT);
            return detail == null || detail.isEmpty() ? base : base + " (" + detail + ")";
        }
    }

    private final List<Status> statuses = new ArrayList<>();

    public synchronized List<Status> load(List<Descriptor> descriptors, Predicate<String> modLoaded, TbLog log) {
        Objects.requireNonNull(modLoaded, "modLoaded");
        Objects.requireNonNull(log, "log");
        ExternalQuests.GLOBAL.setLog(log);
        TalkboxEvents.GLOBAL.setLog(log);
        AddonErrors.setLog(log);
        List<Status> loaded = new ArrayList<>();
        for (Descriptor descriptor : descriptors) {
            if (statuses.stream().anyMatch(status -> status.descriptor().id().equals(descriptor.id()))) {
                continue;
            }
            Status status = loadOne(descriptor, modLoaded, log);
            statuses.add(status);
            loaded.add(status);
        }
        return loaded;
    }

    public synchronized List<Status> statuses() {
        return List.copyOf(statuses);
    }

    public synchronized boolean isActive(String id) {
        return statuses.stream().anyMatch(status -> status.descriptor().id().equals(id) && status.state() == State.ACTIVE);
    }

    public synchronized List<String> describe() {
        List<String> lines = new ArrayList<>();
        if (statuses.isEmpty()) {
            lines.add("No integrations are registered");
        }
        for (Status status : statuses) {
            lines.add(status.describe());
        }
        return lines;
    }

    private static Status loadOne(Descriptor descriptor, Predicate<String> modLoaded, TbLog log) {
        String missing = null;
        for (String modId : descriptor.modIds()) {
            if (!safeLoaded(modLoaded, modId)) {
                missing = modId;
                break;
            }
        }
        if (missing != null) {
            return new Status(descriptor, State.ABSENT, missing + " not installed");
        }
        try {
            Class<?> type = Class.forName(descriptor.className(), true, Integrations.class.getClassLoader());
            Object instance = type.getDeclaredConstructor().newInstance();
            if (!(instance instanceof Integration integration)) {
                throw new IllegalStateException(descriptor.className() + " does not implement Integration");
            }
            integration.register(log);
            log.info("Talkbox " + descriptor.displayName() + " integration enabled");
            return new Status(descriptor, State.ACTIVE, null);
        } catch (Exception | LinkageError e) {
            log.error("Talkbox " + descriptor.displayName() + " integration failed to load; continuing without it", e);
            return new Status(descriptor, State.FAILED, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static boolean safeLoaded(Predicate<String> modLoaded, String modId) {
        try {
            return modLoaded.test(modId);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static Runnable snapshot(Integrations target) {
            List<Status> saved;
            synchronized (target) {
                saved = new ArrayList<>(target.statuses);
            }
            return () -> {
                synchronized (target) {
                    target.statuses.clear();
                    target.statuses.addAll(saved);
                }
            };
        }
    }
}
