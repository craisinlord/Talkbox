package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

final class ScriptPlayers {
    private ScriptPlayers() {}

    static UUID uuid(Object player) {
        if (player instanceof Entity entity) {
            return entity.getUUID();
        }
        if (player instanceof UUID id) {
            return id;
        }
        if (player instanceof CharSequence text) {
            String raw = text.toString().trim();
            try {
                return UUID.fromString(raw);
            } catch (IllegalArgumentException e) {
                return server().map(server -> server.getPlayerList().getPlayerByName(raw)).map(Entity::getUUID).orElse(null);
            }
        }
        return null;
    }

    static ServerPlayer online(UUID player) {
        if (player == null) {
            return null;
        }
        return server().map(server -> server.getPlayerList().getPlayer(player)).orElse(null);
    }

    static Entity entity(UUID id) {
        if (id == null) {
            return null;
        }
        MinecraftServer server = server().orElse(null);
        if (server == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity found = level.getEntity(id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    static TbId id(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return TbId.tryParse(raw.trim(), TbId.DEFAULT_NAMESPACE);
    }

    static String text(TbId id) {
        return id == null ? "" : id.toString();
    }

    private static Optional<MinecraftServer> server() {
        return Talkbox.isInitialized() ? Talkbox.runtime().server() : Optional.empty();
    }
}
