package com.craisinlord.talkbox.mc.entity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

public final class PlayerDeaths {
    private record Dying(ServerPlayer player, Runnable report) {}

    private final Map<UUID, Dying> dying = new LinkedHashMap<>();

    public void add(ServerPlayer player, Runnable report) {
        dying.putIfAbsent(player.getUUID(), new Dying(player, report));
    }

    public void tick() {
        if (dying.isEmpty()) {
            return;
        }
        List<Dying> current = List.copyOf(dying.values());
        dying.clear();
        current.forEach(PlayerDeaths::confirm);
    }

    public void flush(UUID player) {
        Dying found = dying.remove(player);
        if (found != null) {
            confirm(found);
        }
    }

    public void forget(UUID player) {
        dying.remove(player);
    }

    public void clear() {
        dying.clear();
    }

    private static void confirm(Dying dying) {
        if (dying.player().isDeadOrDying() || dying.player().isRemoved()) {
            dying.report().run();
        }
    }
}
