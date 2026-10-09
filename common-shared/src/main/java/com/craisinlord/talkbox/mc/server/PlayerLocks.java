package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.mixin.common.ServerGamePacketListenerAccessor;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class PlayerLocks {
    public static final double MAX_DRIFT_SQR = 0.25;

    private final McServerPlatform platform;
    private final Map<UUID, Anchor> anchors = new HashMap<>();

    private record Anchor(Vec3 position, int teleport) {}

    public PlayerLocks(McServerPlatform platform) {
        this.platform = platform;
    }

    public void lock(UUID player) {
        ServerPlayer online = platform.player(player);
        if (online != null) {
            anchors.put(player, anchor(online));
        }
    }

    public void release(UUID player) {
        anchors.remove(player);
    }

    public void clear() {
        anchors.clear();
    }

    public void tick() {
        Iterator<Map.Entry<UUID, Anchor>> it = anchors.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Anchor> entry = it.next();
            ServerPlayer player = platform.player(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            Anchor anchor = entry.getValue();
            if (!player.isAlive() || teleports(player) != anchor.teleport()) {
                entry.setValue(anchor(player));
                continue;
            }
            double dx = player.getX() - anchor.position().x;
            double dz = player.getZ() - anchor.position().z;
            if (dx * dx + dz * dz > MAX_DRIFT_SQR) {
                player.connection.teleport(anchor.position().x, player.getY(), anchor.position().z, player.getYRot(), player.getXRot());
                entry.setValue(new Anchor(anchor.position(), teleports(player)));
            }
        }
    }

    private static Anchor anchor(ServerPlayer player) {
        return new Anchor(player.position(), teleports(player));
    }

    private static int teleports(ServerPlayer player) {
        return ((ServerGamePacketListenerAccessor) player.connection).talkbox$awaitingTeleport();
    }
}
