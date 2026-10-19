package com.craisinlord.talkbox.core.trade.client;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.trade.net.CatalogTable;
import com.craisinlord.talkbox.core.trade.net.TradeCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ClientTradeCatalog {
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final TbLog log;
    private volatile List<CatalogTable> tables = List.of();
    private volatile long revision;
    private volatile boolean wanted;
    private volatile boolean unsent;
    private List<CatalogTable> pending;

    public ClientTradeCatalog() {
        this(null);
    }

    public ClientTradeCatalog(TbLog log) {
        this.log = log;
    }

    public void want() {
        if (!wanted) {
            wanted = true;
            unsent = true;
        }
    }

    public boolean takeRequest() {
        if (!unsent) {
            return false;
        }
        unsent = false;
        return true;
    }

    public List<CatalogTable> tables() {
        return tables;
    }

    public long revision() {
        return revision;
    }

    public boolean isEmpty() {
        return tables.isEmpty();
    }

    public Optional<CatalogTable> table(TbId id) {
        for (CatalogTable table : tables) {
            if (table.tradeId().equals(id)) {
                return Optional.of(table);
            }
        }
        return Optional.empty();
    }

    public boolean accept(TradeCatalog part) {
        Objects.requireNonNull(part, "part");
        if (part.first() || pending == null) {
            pending = new ArrayList<>();
        }
        pending.addAll(part.tables());
        if (!part.last()) {
            return false;
        }
        List<CatalogTable> complete = List.copyOf(pending);
        pending = null;
        if (complete.equals(tables)) {
            return false;
        }
        tables = complete;
        changed();
        return true;
    }

    public void clear() {
        unsent = wanted;
        pending = null;
        if (tables.isEmpty()) {
            return;
        }
        tables = List.of();
        changed();
    }

    public void addListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    private void changed() {
        revision++;
        for (Runnable listener : listeners) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                if (log != null) {
                    log.error("Talkbox trade catalog listener failed", e);
                }
            }
        }
    }
}
