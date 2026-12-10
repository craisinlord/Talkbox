package com.craisinlord.talkbox.compat;

import com.craisinlord.talkbox.Talkbox;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class OnlinePlayers {
    private OnlinePlayers() {}

    public static ServerPlayer get(UUID player) {
        MinecraftServer server = Talkbox.runtime().server().orElse(null);
        return server == null || player == null ? null : server.getPlayerList().getPlayer(player);
    }
}
