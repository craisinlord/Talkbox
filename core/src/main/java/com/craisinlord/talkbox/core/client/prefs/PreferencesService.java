package com.craisinlord.talkbox.core.client.prefs;

import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.ClientPreferencesStore;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public final class PreferencesService {
    public static final String DIRECTORY = "talkbox";
    public static final String FILE_NAME = "client.json";

    private final ClientPreferencesStore store;
    private final TbLog log;
    private final List<Consumer<ClientPreferences>> listeners = new ArrayList<>();
    private ClientPreferences current = ClientPreferences.DEFAULTS;

    public PreferencesService(ClientPreferencesStore store, TbLog log) {
        this.store = Objects.requireNonNull(store, "store");
        this.log = Objects.requireNonNull(log, "log");
    }

    public static Path fileIn(Path gameDirectory) {
        return gameDirectory.resolve(DIRECTORY).resolve(FILE_NAME);
    }

    public Path file() {
        return store.file();
    }

    public ClientPreferences load() {
        current = store.load();
        for (String warning : store.warnings()) {
            log.warn("Talkbox client preferences: " + warning);
        }
        notifyListeners();
        return current;
    }

    public ClientPreferences current() {
        return current;
    }

    public boolean update(ClientPreferences next) {
        current = Objects.requireNonNull(next, "next");
        notifyListeners();
        try {
            store.save(next);
            return true;
        } catch (IOException e) {
            log.error("Talkbox could not save " + store.file(), e);
            return false;
        }
    }

    public void addListener(Consumer<ClientPreferences> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    private void notifyListeners() {
        for (Consumer<ClientPreferences> listener : listeners) {
            listener.accept(current);
        }
    }
}
