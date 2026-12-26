package com.craisinlord.talkbox.core.state.persist;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.store.GlobalState;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import com.craisinlord.talkbox.core.state.store.SectionStore;
import com.craisinlord.talkbox.core.state.store.StateLimits;
import com.craisinlord.talkbox.core.state.store.TrackedState;
import com.craisinlord.talkbox.core.state.store.WorldState;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class TalkboxStorage implements AutoCloseable {
    private final StoragePaths paths;
    private final StateLimits limits;
    private final StorageSchemas schemas;
    private final StorageListener listener;
    private final DocumentFiles documents;
    private final ExecutorService io;
    private final boolean ownsExecutor;
    private final WriteQueue writes;
    private final Map<UUID, PlayerState> players = new ConcurrentHashMap<>();
    private final Map<UUID, CompletableFuture<PlayerState>> loading = new ConcurrentHashMap<>();
    private final GlobalState global;
    private final WorldState world;
    private volatile boolean closed;

    private TalkboxStorage(Builder builder) {
        this.paths = new StoragePaths(builder.root);
        this.limits = builder.limits;
        this.schemas = builder.schemas;
        this.listener = builder.listener;
        this.documents = new DocumentFiles(builder.clock, builder.listener);
        this.global = load(paths.globalFile(), schemas.global(), GlobalStateCodec::decode, GlobalState::new);
        this.world = load(paths.worldFile(), schemas.world(), WorldStateCodec::decode, WorldState::new);
        this.ownsExecutor = builder.executor == null;
        this.io = ownsExecutor ? Executors.newSingleThreadExecutor(TalkboxStorage::newIoThread) : builder.executor;
        this.writes = new WriteQueue(io, listener);
    }

    public static Builder builder(Path root) {
        return new Builder(root);
    }

    public StoragePaths paths() {
        return paths;
    }

    public StateLimits limits() {
        return limits;
    }

    public GlobalState global() {
        return global;
    }

    public WorldState world() {
        return world;
    }

    public Optional<PlayerState> player(UUID playerId) {
        return Optional.ofNullable(players.get(playerId));
    }

    public Collection<PlayerState> loadedPlayers() {
        return List.copyOf(players.values());
    }

    public CompletableFuture<PlayerState> loadPlayer(UUID playerId) {
        ensureOpen();
        PlayerState cached = players.get(playerId);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        CompletableFuture<PlayerState> created = new CompletableFuture<>();
        CompletableFuture<PlayerState> existing = loading.putIfAbsent(playerId, created);
        if (existing != null) {
            return existing;
        }
        try {
            io.execute(() -> completeLoad(playerId, created));
        } catch (RuntimeException e) {
            loading.remove(playerId, created);
            created.completeExceptionally(e);
        }
        return created;
    }

    public PlayerState loadPlayerNow(UUID playerId) {
        try {
            return loadPlayer(playerId).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw e;
        }
    }

    public void unloadPlayer(UUID playerId) {
        PlayerState state = players.get(playerId);
        if (state == null) {
            return;
        }
        if (state.isDirty()) {
            if (!enqueuePlayer(state, true)) {
                return;
            }
            writes.schedule();
        }
        players.remove(playerId, state);
    }

    public boolean savePlayer(UUID playerId) {
        PlayerState state = players.get(playerId);
        if (state == null || !state.isDirty() || !enqueuePlayer(state, false)) {
            return false;
        }
        writes.schedule();
        return true;
    }

    public int saveShared() {
        int queued = enqueueShared();
        writes.schedule();
        return queued;
    }

    public int saveDirty() {
        int queued = 0;
        for (PlayerState state : players.values()) {
            if (state.isDirty() && enqueuePlayer(state, false)) {
                queued++;
            }
        }
        queued += enqueueShared();
        writes.schedule();
        return queued;
    }

    private int enqueueShared() {
        int queued = 0;
        if (global.isDirty() && enqueue(paths.globalFile(), schemas.global(), global, () -> GlobalStateCodec.encode(global), false)) {
            queued++;
        }
        if (world.isDirty() && enqueue(paths.worldFile(), schemas.world(), world, () -> WorldStateCodec.encode(world), false)) {
            queued++;
        }
        return queued;
    }

    public void flushAll() {
        saveDirty();
        writes.drain();
    }

    public int pendingWrites() {
        return writes.pendingCount();
    }

    public long completedBatches() {
        return writes.batchCount();
    }

    public boolean hasPlayer(UUID playerId) {
        ensureOpen();
        if (players.containsKey(playerId) || loading.containsKey(playerId)) {
            return true;
        }
        Path file = paths.playerFile(playerId);
        return writes.exclusive(() -> writes.unwritten(file).isPresent() || Files.exists(file) || Files.exists(AtomicFileWriter.backupFile(file)));
    }

    public boolean editPlayer(UUID playerId, Consumer<PlayerState> edit) {
        ensureOpen();
        CompletableFuture<PlayerState> inFlight = loading.get(playerId);
        if (inFlight != null) {
            inFlight.join();
        }
        PlayerState online = players.get(playerId);
        if (online != null) {
            edit.accept(online);
            return true;
        }
        PlayerState offline = writes.exclusive(() -> readPlayer(playerId));
        edit.accept(offline);
        if (offline.isDirty()) {
            enqueuePlayer(offline, true);
            writes.schedule();
        }
        return false;
    }

    public boolean resetPlayer(UUID playerId) {
        return editPlayer(playerId, PlayerState::resetAll);
    }

    public boolean resetNpc(UUID playerId, TbId npc) {
        return editPlayer(playerId, state -> state.resetNpc(npc));
    }

    public boolean resetPlayerSection(UUID playerId, String sectionKey) {
        return editPlayer(playerId, state -> state.resetSection(sectionKey));
    }

    public void resetGlobals() {
        global.reset();
    }

    public Set<UUID> storedPlayers() {
        try {
            return paths.storedPlayers();
        } catch (IOException e) {
            throw new StorageException("Could not list " + paths.playersDir(), e);
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        try {
            flushAll();
        } finally {
            closed = true;
            shutdownExecutor();
        }
    }

    private void shutdownExecutor() {
        if (ownsExecutor) {
            io.shutdown();
            try {
                if (!io.awaitTermination(30, TimeUnit.SECONDS)) {
                    io.shutdownNow();
                }
            } catch (InterruptedException e) {
                io.shutdownNow();
                Thread.currentThread().interrupt();
            }
            writes.drain();
        }
    }

    private void completeLoad(UUID playerId, CompletableFuture<PlayerState> future) {
        try {
            PlayerState read = writes.exclusive(() -> readPlayer(playerId));
            PlayerState winner = players.computeIfAbsent(playerId, id -> read);
            loading.remove(playerId, future);
            future.complete(winner);
        } catch (Throwable t) {
            loading.remove(playerId, future);
            future.completeExceptionally(t);
        }
    }

    private PlayerState readPlayer(UUID playerId) {
        Path file = paths.playerFile(playerId);
        BiFunction<JsonObject, Consumer<String>, PlayerState> decoder = (json, issues) -> PlayerStateCodec.decode(playerId, json, limits, issues);
        Optional<PlayerState> unwritten = writes.unwritten(file)
                .flatMap(text -> documents.readText(text, schemas.player()))
                .map(loaded -> decode(file, loaded, decoder));
        if (unwritten.isPresent()) {
            return reportingSections(file, unwritten.get());
        }
        return load(file, schemas.player(), decoder, () -> new PlayerState(playerId, limits));
    }

    private boolean enqueuePlayer(PlayerState state, boolean renderNow) {
        return enqueue(paths.playerFile(state.playerId()), schemas.player(), state, () -> PlayerStateCodec.encode(state), renderNow);
    }

    private boolean enqueue(Path file, DocumentKind kind, TrackedState state, Supplier<JsonObject> encoder, boolean renderNow) {
        long revision = state.dirty().revision();
        Supplier<String> content;
        try {
            JsonObject encoded = encoder.get();
            if (renderNow) {
                String rendered = documents.serialize(kind, encoded);
                content = () -> rendered;
            } else {
                content = () -> documents.serialize(kind, encoded);
            }
        } catch (RuntimeException e) {
            listener.onEvent(StorageEvent.encodeFailed(file, e));
            return false;
        }
        writes.enqueue(file, content, () -> state.dirty().markSaved(revision));
        return true;
    }

    private <S extends TrackedState> S load(Path file, DocumentKind kind, BiFunction<JsonObject, Consumer<String>, S> decoder, Supplier<S> fresh) {
        S state = null;
        ReadResult result = documents.read(file, kind);
        if (result instanceof ReadResult.Loaded loaded) {
            try {
                state = decode(file, loaded, decoder);
            } catch (RuntimeException e) {
                documents.quarantine(file, StorageEvent.Type.CORRUPT_BACKED_UP, DocumentFiles.CORRUPT_LABEL, "Could not decode: " + e);
            }
        }
        if (state == null) {
            state = restoreBackup(file, kind, decoder);
        }
        if (state == null) {
            state = fresh.get();
        }
        return reportingSections(file, state);
    }

    private <S extends TrackedState> S reportingSections(Path file, S state) {
        state.sections().onEvent((key, event, error) -> reportSection(file, key, event, error));
        return state;
    }

    private <S extends TrackedState> S restoreBackup(Path file, DocumentKind kind, BiFunction<JsonObject, Consumer<String>, S> decoder) {
        ReadResult.Loaded loaded = documents.readBackup(file, kind).orElse(null);
        if (loaded == null) {
            return null;
        }
        Path backup = AtomicFileWriter.backupFile(file);
        S state;
        try {
            state = decode(backup, loaded, decoder);
        } catch (RuntimeException e) {
            listener.onEvent(StorageEvent.failure(StorageEvent.Type.INVALID_DATA, backup, "Backup could not be decoded: " + e, e));
            return null;
        }
        state.markDirty();
        listener.onEvent(StorageEvent.backedUp(StorageEvent.Type.RESTORED_FROM_BACKUP, file, backup, "Restored the previous save"));
        return state;
    }

    private <S extends TrackedState> S decode(Path file, ReadResult.Loaded loaded, BiFunction<JsonObject, Consumer<String>, S> decoder) {
        List<String> issues = new ArrayList<>();
        S state = decoder.apply(loaded.document(), issues::add);
        if (!issues.isEmpty()) {
            listener.onEvent(StorageEvent.of(StorageEvent.Type.INVALID_DATA, file, String.join("; ", issues)));
        }
        if (loaded.migrated()) {
            state.markDirty();
        }
        return state;
    }

    private void reportSection(Path file, String key, SectionStore.Event event, RuntimeException error) {
        switch (event) {
            case SET_ASIDE -> listener.onEvent(new StorageEvent(StorageEvent.Type.SECTION_SET_ASIDE, file, Optional.empty(),
                    "Section '" + key + "' could not be read and was set aside in '" + SectionCodec.QUARANTINED_KEY + "': " + error,
                    Optional.ofNullable(error)));
            case KEPT_ASIDE -> listener.onEvent(StorageEvent.of(StorageEvent.Type.SECTION_SET_ASIDE, file,
                    "Section '" + key + "' has older data set aside in '" + SectionCodec.QUARANTINED_KEY + "'; newer data is in use"));
            case RESTORED -> listener.onEvent(StorageEvent.of(StorageEvent.Type.SECTION_RESTORED, file,
                    "Section '" + key + "' was restored from data that had been set aside"));
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Storage is closed");
        }
    }

    private static Thread newIoThread(Runnable task) {
        Thread thread = new Thread(task, "Talkbox-IO");
        thread.setDaemon(true);
        return thread;
    }

    public static final class Builder {
        private final Path root;
        private StateLimits limits = StateLimits.DEFAULT;
        private StorageSchemas schemas = StorageSchemas.CURRENT;
        private StorageListener listener = StorageListener.NONE;
        private ExecutorService executor;
        private Clock clock = Clock.systemUTC();

        private Builder(Path root) {
            this.root = Objects.requireNonNull(root, "root");
        }

        public Builder limits(StateLimits value) {
            this.limits = Objects.requireNonNull(value, "limits");
            return this;
        }

        public Builder schemas(StorageSchemas value) {
            this.schemas = Objects.requireNonNull(value, "schemas");
            return this;
        }

        public Builder listener(StorageListener value) {
            this.listener = Objects.requireNonNull(value, "listener");
            return this;
        }

        public Builder executor(ExecutorService value) {
            this.executor = Objects.requireNonNull(value, "executor");
            return this;
        }

        public Builder clock(Clock value) {
            this.clock = Objects.requireNonNull(value, "clock");
            return this;
        }

        public TalkboxStorage open() {
            return new TalkboxStorage(this);
        }
    }
}
