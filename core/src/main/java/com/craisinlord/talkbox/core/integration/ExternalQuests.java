package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.integration.ExternalQuestOp;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestState;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestSystem;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ExternalQuests {
    public static final ExternalQuests GLOBAL = new ExternalQuests();

    private final Map<String, ExternalQuestSystem> systems = new LinkedHashMap<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();
    private volatile TbLog log = TbLog.SILENT;

    public synchronized ExternalQuestSystem register(ExternalQuestSystem system) {
        Objects.requireNonNull(system, "system");
        String id = Objects.requireNonNull(system.id(), "id");
        if (systems.containsKey(id)) {
            throw new IllegalStateException("Duplicate external quest system: " + id);
        }
        systems.put(id, system);
        return system;
    }

    public synchronized Optional<ExternalQuestSystem> get(String id) {
        return Optional.ofNullable(systems.get(id));
    }

    public synchronized boolean isPresent(String id) {
        return systems.containsKey(id);
    }

    boolean requirePresent(String system) {
        if (isPresent(system)) {
            return true;
        }
        warnMissing(system);
        return false;
    }

    public synchronized List<ExternalQuestSystem> all() {
        return new ArrayList<>(systems.values());
    }

    public void setLog(TbLog log) {
        this.log = Objects.requireNonNull(log, "log");
    }

    public ExternalQuestState questState(String system, UUID player, String quest) {
        Optional<ExternalQuestSystem> found = get(system);
        if (found.isEmpty()) {
            warnMissing(system);
            return ExternalQuestState.UNKNOWN;
        }
        try {
            ExternalQuestState state = found.get().questState(player, quest);
            return state == null ? ExternalQuestState.UNKNOWN : state;
        } catch (RuntimeException | LinkageError e) {
            warnFailure(system, "reading quest " + quest, e);
            return ExternalQuestState.UNKNOWN;
        }
    }

    public ExternalQuestState taskState(String system, UUID player, String quest, String task) {
        Optional<ExternalQuestSystem> found = get(system);
        if (found.isEmpty()) {
            warnMissing(system);
            return ExternalQuestState.UNKNOWN;
        }
        try {
            ExternalQuestState state = found.get().taskState(player, quest, task);
            return state == null ? ExternalQuestState.UNKNOWN : state;
        } catch (RuntimeException | LinkageError e) {
            warnFailure(system, "reading task " + task, e);
            return ExternalQuestState.UNKNOWN;
        }
    }

    public long taskProgress(String system, UUID player, String quest, String task) {
        Optional<ExternalQuestSystem> found = get(system);
        if (found.isEmpty()) {
            warnMissing(system);
            return 0L;
        }
        try {
            return found.get().taskProgress(player, quest, task);
        } catch (RuntimeException | LinkageError e) {
            warnFailure(system, "reading progress of " + task, e);
            return 0L;
        }
    }

    public boolean perform(String system, UUID player, ExternalQuestOp op) {
        Optional<ExternalQuestSystem> found = get(system);
        if (found.isEmpty()) {
            warnMissing(system);
            return false;
        }
        try {
            return found.get().perform(player, op);
        } catch (RuntimeException | LinkageError e) {
            warnFailure(system, op.describe(), e);
            return false;
        }
    }

    private void warnMissing(String system) {
        if (warned.add("missing:" + system)) {
            log.warn("Talkbox content uses the " + system + " integration, but that mod is not installed; its conditions are false and its actions do nothing");
        }
    }

    private void warnFailure(String system, String what, Throwable error) {
        if (warned.add("failed:" + system + ":" + what)) {
            log.error("Talkbox " + system + " integration failed while " + what, error);
        }
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static Runnable snapshot(ExternalQuests target) {
            Map<String, ExternalQuestSystem> saved;
            synchronized (target) {
                saved = new LinkedHashMap<>(target.systems);
            }
            TbLog savedLog = target.log;
            return () -> {
                synchronized (target) {
                    target.systems.clear();
                    target.systems.putAll(saved);
                }
                target.warned.clear();
                target.log = savedLog;
            };
        }
    }
}
