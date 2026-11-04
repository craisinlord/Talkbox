package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.ContentKey;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class EditorLeases {
    public static final long IDLE_MILLIS = 10L * 60 * 1000;

    private record Lease(UUID player, long used) {}

    private final Map<ContentKey, Lease> leases = new HashMap<>();

    public Optional<UUID> holder(ContentKey file, long now) {
        Lease lease = leases.get(file);
        if (lease != null && now - lease.used() >= IDLE_MILLIS) {
            leases.remove(file);
            return Optional.empty();
        }
        return Optional.ofNullable(lease).map(Lease::player);
    }

    public boolean acquire(ContentKey file, UUID player, long now) {
        Optional<UUID> holder = holder(file, now);
        if (holder.isPresent() && !holder.get().equals(player)) {
            return false;
        }
        leases.put(file, new Lease(player, now));
        return true;
    }

    public Optional<UUID> takeOver(ContentKey file, UUID player, long now) {
        Optional<UUID> before = holder(file, now).filter(holder -> !holder.equals(player));
        leases.put(file, new Lease(player, now));
        return before;
    }

    public boolean holds(ContentKey file, UUID player, long now) {
        return holder(file, now).filter(player::equals).isPresent();
    }

    public void release(UUID player) {
        leases.values().removeIf(lease -> lease.player().equals(player));
    }

    public void clear() {
        leases.clear();
    }
}
