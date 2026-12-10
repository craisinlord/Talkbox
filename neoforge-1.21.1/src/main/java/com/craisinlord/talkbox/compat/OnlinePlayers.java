package com.craisinlord.talkbox.compat;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public final class OnlinePlayers {
    private OnlinePlayers() {}

    public static ServerPlayer get(UUID player) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null || player == null ? null : server.getPlayerList().getPlayer(player);
    }
}
