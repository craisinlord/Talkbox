package com.craisinlord.talkbox.core.load;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class CategoryLoaders {
    public static final CategoryLoaders GLOBAL = new CategoryLoaders();

    private final Map<String, CategoryLoader<?>> loaders = new LinkedHashMap<>();
    private boolean frozen;

    public synchronized <T> CategoryLoader<T> register(CategoryLoader<T> loader) {
        Objects.requireNonNull(loader, "loader");
        String category = Objects.requireNonNull(loader.category(), "category");
        if (frozen) {
            throw new IllegalStateException("Category loaders are frozen; register '" + category + "' during mod initialization");
        }
        if (ContentCategories.BUILT_IN.contains(category)) {
            throw new IllegalStateException("Category '" + category + "' is built in and cannot be replaced");
        }
        if (loaders.containsKey(category)) {
            throw new IllegalStateException("Duplicate category loader: " + category);
        }
        loaders.put(category, loader);
        return loader;
    }

    public synchronized void registerIfMissing(CategoryLoader<?> loader) {
        if (!loaders.containsKey(loader.category())) {
            register(loader);
        }
    }

    public synchronized Optional<CategoryLoader<?>> get(String category) {
        return Optional.ofNullable(loaders.get(category));
    }

    public synchronized List<CategoryLoader<?>> all() {
        return List.copyOf(loaders.values());
    }

    public synchronized void freeze() {
        frozen = true;
    }

    public synchronized boolean isFrozen() {
        return frozen;
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static Runnable snapshot(CategoryLoaders target) {
            Map<String, CategoryLoader<?>> saved;
            boolean savedFrozen;
            synchronized (target) {
                saved = new LinkedHashMap<>(target.loaders);
                savedFrozen = target.frozen;
            }
            return () -> {
                synchronized (target) {
                    target.loaders.clear();
                    target.loaders.putAll(saved);
                    target.frozen = savedFrozen;
                }
            };
        }
    }
}
