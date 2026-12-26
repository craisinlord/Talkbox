package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.integration.QuestChanges;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.net.message.Hello;
import com.craisinlord.talkbox.core.net.message.QuestRemoved;
import com.craisinlord.talkbox.core.net.message.SyncSettings;
import com.craisinlord.talkbox.core.quest.engine.JournalEntry;
import com.craisinlord.talkbox.core.quest.engine.PlayerQuests;
import com.craisinlord.talkbox.core.quest.engine.QuestChange;
import com.craisinlord.talkbox.core.quest.engine.QuestDelta;
import com.craisinlord.talkbox.core.quest.engine.QuestListener;
import com.craisinlord.talkbox.core.quest.engine.QuestProgress;
import com.craisinlord.talkbox.core.state.persist.TalkboxStorage;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

final class PlayerLifecycle implements ServerService {
    private static final int MAX_AFTER_LOAD = 256;

    private final TalkboxServer server;
    private final Set<UUID> connected = new HashSet<>();
    private final Set<UUID> ready = new HashSet<>();
    private final Map<UUID, OnlinePlayer> online = new LinkedHashMap<>();
    private final Map<UUID, Boolean> pendingJoin = new HashMap<>();
    private final Map<UUID, Long> joins = new HashMap<>();
    private final Map<UUID, List<Runnable>> afterLoad = new HashMap<>();
    private long joinCounter;

    PlayerLifecycle(TalkboxServer server) {
        this.server = server;
    }

    void join(UUID player, TalkboxStorage storage) {
        Objects.requireNonNull(player, "player");
        connected.add(player);
        ready.remove(player);
        pendingJoin.remove(player);
        server.outbound().send(player, Hello.current(server.options().modVersion()));
        server.outbound().send(player, new SyncSettings(server.editor().settings(player).toJson().toString()));
        long join = ++joinCounter;
        joins.put(player, join);
        storage.loadPlayer(player).whenComplete((state, error) -> server.platform().runOnServerThread(() -> attach(storage, player, join, state, error)));
    }

    OnlinePlayer leave(UUID player) {
        connected.remove(player);
        ready.remove(player);
        pendingJoin.remove(player);
        joins.remove(player);
        dropTasks(player, "they left before their state was ready");
        return online.remove(player);
    }

    void clientReady(UUID player) {
        if (!connected.contains(player)) {
            return;
        }
        if (!ready.add(player)) {
            return;
        }
        server.npcViews().clientReady(player);
        OnlinePlayer state = online.get(player);
        if (state != null) {
            resync(state);
            joined(player);
        }
    }

    void rebuild(UUID player, List<TbId> previousQuests) {
        OnlinePlayer state = online.get(player);
        if (state == null) {
            return;
        }
        state.memoryReset();
        attachQuests(state);
        server.npcViews().markDirty(player);
        if (ready.contains(player)) {
            for (TbId quest : previousQuests) {
                server.outbound().send(player, QuestMessages.forQuest(state.quests(), quest));
            }
            resync(state);
        }
    }

    @Override
    public String serviceName() {
        return "players";
    }

    @Override
    public void contentReloaded(ContentSet content) {
        for (OnlinePlayer player : new ArrayList<>(online.values())) {
            Set<TbId> before = journalIds(player);
            attachQuests(player);
            if (ready.contains(player.id())) {
                resyncJournal(player, before);
            }
        }
    }

    private void resyncJournal(OnlinePlayer player, Set<TbId> before) {
        before.removeAll(journalIds(player));
        for (TbId removed : before) {
            server.outbound().send(player.id(), new QuestRemoved(removed));
        }
        sendJournal(player);
        server.waypoints().update(player);
    }

    private static Set<TbId> journalIds(OnlinePlayer player) {
        Set<TbId> ids = new LinkedHashSet<>();
        for (JournalEntry entry : player.quests().journal()) {
            ids.add(entry.quest());
        }
        return ids;
    }

    private void sendJournal(OnlinePlayer player) {
        for (JournalEntry entry : player.quests().journal()) {
            server.outbound().send(player.id(), QuestMessages.delta(player.quests(), entry).withInitialSync(true));
        }
    }

    void stop(TalkboxStorage storage) {
        for (UUID player : new ArrayList<>(online.keySet())) {
            storage.unloadPlayer(player);
        }
        online.clear();
        connected.clear();
        ready.clear();
        pendingJoin.clear();
        joins.clear();
        afterLoad.clear();
    }

    boolean whenLoaded(UUID player, Runnable task) {
        if (online.containsKey(player) && ready.contains(player)) {
            runLoaded(player, List.of(task));
            return true;
        }
        if (!connected.contains(player)) {
            return false;
        }
        List<Runnable> tasks = afterLoad.computeIfAbsent(player, key -> new ArrayList<>());
        return tasks.size() < MAX_AFTER_LOAD && tasks.add(task);
    }

    private void runLoaded(UUID player, List<Runnable> tasks) {
        for (Runnable task : tasks) {
            try {
                task.run();
            } catch (RuntimeException e) {
                server.platform().log().error("Talkbox failed to run a task for " + player, e);
            }
        }
    }

    boolean isConnected(UUID player) {
        return connected.contains(player);
    }

    boolean isReady(UUID player) {
        return ready.contains(player);
    }

    Optional<OnlinePlayer> get(UUID player) {
        return Optional.ofNullable(online.get(player));
    }

    Collection<OnlinePlayer> players() {
        return Collections.unmodifiableCollection(online.values());
    }

    List<UUID> readyPlayers() {
        List<UUID> players = new ArrayList<>();
        for (UUID player : online.keySet()) {
            if (ready.contains(player)) {
                players.add(player);
            }
        }
        return players;
    }

    List<UUID> readyIds() {
        return new ArrayList<>(ready);
    }

    static boolean isFresh(PlayerState state) {
        return state.variables().isEmpty() && state.npcs().isEmpty() && state.sections().isEmpty() && state.nodeVisits().isEmpty()
                && state.seenRefs().isEmpty() && state.takenChoices().isEmpty() && state.counters().isEmpty();
    }

    private void attach(TalkboxStorage target, UUID player, long join, PlayerState state, Throwable error) {
        if (target != server.currentStorage() || !server.isStarted()) {
            return;
        }
        if (!connected.contains(player)) {
            if (state != null) {
                target.unloadPlayer(player);
            }
            return;
        }
        if (!Long.valueOf(join).equals(joins.get(player))) {
            return;
        }
        if (error != null || state == null) {
            server.platform().log().error("Talkbox could not load the state of " + player, error);
            dropTasks(player, "their state could not be loaded");
            return;
        }
        pendingJoin.put(player, isFresh(state));
        OnlinePlayer loaded = new OnlinePlayer(player, state, server::choiceRef);
        attachQuests(loaded);
        online.put(player, loaded);
        server.teams().sync(loaded);
        server.npcViews().markDirty(player);
        if (ready.contains(player)) {
            resync(loaded);
            joined(player);
        }
    }

    private void dropTasks(UUID player, String why) {
        List<Runnable> tasks = afterLoad.remove(player);
        if (tasks != null) {
            server.platform().log().warn("Talkbox lost " + tasks.size() + " change(s) for " + player + ": " + why);
        }
    }

    private void joined(UUID player) {
        List<Runnable> tasks = afterLoad.remove(player);
        if (tasks != null) {
            runLoaded(player, tasks);
        }
        Boolean fresh = pendingJoin.remove(player);
        if (fresh != null) {
            server.triggers().onJoin(player, fresh);
        }
    }

    void attachQuests(OnlinePlayer player) {
        QuestProgress progress = player.progress();
        player.attachQuests(new PlayerQuests(server.content().quests(), progress,
                () -> server.questContext(player),
                new QuestListener() {
                    @Override
                    public void onChange(QuestChange change, QuestDelta snapshot) {
                        onQuestChange(player, progress, change);
                    }

                    @Override
                    public void turn(Runnable body) {
                        server.reactions().turn(body);
                    }

                    @Override
                    public void within(TbId quest, Runnable body) {
                        server.villages().within(player.id(), quest, body);
                    }
                }));
    }

    private void onQuestChange(OnlinePlayer player, QuestProgress progress, QuestChange change) {
        server.villages().questChanged(player, change);
        player.state().markDirty();
        player.markMarkersDirty();
        boolean current = online.get(player.id()) == player && player.progress() == progress;
        if (!current) {
            return;
        }
        boolean shown = ready.contains(player.id());
        if (shown) {
            server.outbound().send(player.id(), QuestMessages.forQuest(player.quests(), change.quest()));
            player.markWaypointsDirty();
        }
        server.react("quest change", () -> {
            if (online.get(player.id()) == player) {
                questChanged(player.id(), change, shown);
            }
        });
    }

    private void questChanged(UUID player, QuestChange change, boolean shown) {
        if (shown) {
            server.barks().questChanged(player, change);
        }
        if (change instanceof QuestChange.TurnedIn) {
            server.criteria().questCompleted(player, change.quest());
        }
        QuestChanges.kind(change).ifPresent(kind -> TalkboxEvents.GLOBAL.questChanged(player, change.quest(), kind));
        server.triggers().onQuestChange(player, change);
    }

    void resync(OnlinePlayer player) {
        sendJournal(player);
        server.markers().update(player);
        server.waypoints().forget(player);
        server.waypoints().update(player);
        server.relationships().resync(player.id());
    }
}
