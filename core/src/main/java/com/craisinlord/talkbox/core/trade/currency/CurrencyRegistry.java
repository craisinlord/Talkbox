package com.craisinlord.talkbox.core.trade.currency;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class CurrencyRegistry {
    public static final CurrencyRegistry GLOBAL = new CurrencyRegistry();

    private final Map<TbId, CurrencyProvider> providers = new LinkedHashMap<>();
    private boolean frozen;

    public synchronized CurrencyProvider register(CurrencyProvider provider) {
        Objects.requireNonNull(provider, "provider");
        TbId id = Objects.requireNonNull(provider.id(), "id");
        if (frozen) {
            throw new IllegalStateException("Currencies are frozen; register '" + id + "' during mod initialization");
        }
        if (providers.containsKey(id)) {
            throw new IllegalStateException("Duplicate currency: " + id);
        }
        providers.put(id, provider);
        return provider;
    }

    public synchronized Optional<CurrencyProvider> get(TbId id) {
        return Optional.ofNullable(providers.get(id));
    }

    public synchronized Optional<CurrencyProvider> available(TbId id) {
        CurrencyProvider provider = providers.get(id);
        return provider != null && isAvailable(provider) ? Optional.of(provider) : Optional.empty();
    }

    public synchronized boolean contains(TbId id) {
        return providers.containsKey(id);
    }

    public synchronized List<CurrencyProvider> all() {
        return List.copyOf(providers.values());
    }

    public synchronized void freeze() {
        frozen = true;
    }

    public synchronized boolean isFrozen() {
        return frozen;
    }

    private static boolean isAvailable(CurrencyProvider provider) {
        try {
            return provider.available();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static Runnable snapshot(CurrencyRegistry target) {
            Map<TbId, CurrencyProvider> saved;
            boolean savedFrozen;
            synchronized (target) {
                saved = new LinkedHashMap<>(target.providers);
                savedFrozen = target.frozen;
            }
            return () -> {
                synchronized (target) {
                    target.providers.clear();
                    target.providers.putAll(saved);
                    target.frozen = savedFrozen;
                }
            };
        }
    }
}
