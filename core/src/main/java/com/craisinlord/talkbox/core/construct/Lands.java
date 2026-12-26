package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class Lands {
    public static final Lands GLOBAL = new Lands();

    public record Chunk(int x, int z) {}

    public interface Provider {
        boolean claimed(TbId dimension, int chunkX, int chunkZ);

        boolean mayBuild(TbId dimension, int chunkX, int chunkZ, UUID player);
    }

    private final Map<String, Provider> providers = new ConcurrentHashMap<>();

    public void provider(String name, Provider provider) {
        providers.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(provider, "provider"));
    }

    public void remove(String name) {
        providers.remove(name);
    }

    public boolean claimed(TbId dimension, int chunkX, int chunkZ) {
        return any(provider -> provider.claimed(dimension, chunkX, chunkZ));
    }

    public boolean closedTo(UUID playerOrNull, TbId dimension, Collection<Chunk> chunks) {
        if (providers.isEmpty()) {
            return false;
        }
        for (Chunk chunk : chunks) {
            if (any(provider -> provider.claimed(dimension, chunk.x(), chunk.z())
                    && (playerOrNull == null || !provider.mayBuild(dimension, chunk.x(), chunk.z(), playerOrNull)))) {
                return true;
            }
        }
        return false;
    }

    private boolean any(Predicate<Provider> test) {
        for (Provider provider : providers.values()) {
            try {
                if (test.test(provider)) {
                    return true;
                }
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
        }
        return false;
    }
}
