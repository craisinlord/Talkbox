package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import com.craisinlord.talkbox.core.api.Value;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import net.minecraft.server.level.ServerPlayer;

final class FtbAccess {
    private FtbAccess() {}

    static Optional<ServerPlayer> player(UUID id) {
        if (id == null || !Talkbox.isInitialized()) {
            return Optional.empty();
        }
        return Talkbox.runtime().server().map(server -> server.getPlayerList().getPlayer(id));
    }

    static <T> T withTeam(UUID playerId, BiFunction<ServerQuestFile, TeamData, T> call, T fallback) {
        Optional<ServerPlayer> player = player(playerId);
        if (player.isEmpty()) {
            return fallback;
        }
        Optional<ServerQuestFile> file = ServerQuestFile.getInstance().filter(QuestObjectBase::isValid);
        if (file.isEmpty()) {
            return fallback;
        }
        Optional<TeamData> team = file.get().getTeamData(player.get());
        if (team.isEmpty()) {
            return fallback;
        }
        T result = call.apply(file.get(), team.get());
        return result == null ? fallback : result;
    }

    static long parseId(String code) {
        if (code == null || code.isBlank()) {
            return 0L;
        }
        return QuestObjectBase.parseCodeString(code.trim());
    }

    static void refreshMarkers(Collection<ServerPlayer> players) {
        if (players == null) {
            return;
        }
        for (ServerPlayer player : players) {
            if (player != null) {
                TalkboxServerApi.refreshMarkers(player.getUUID());
            }
        }
    }

    static Value parseValue(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty() || text.equalsIgnoreCase("true")) {
            return Value.TRUE;
        }
        if (text.equalsIgnoreCase("false")) {
            return Value.FALSE;
        }
        try {
            double number = Double.parseDouble(text);
            if (Double.isFinite(number) && !text.toLowerCase(Locale.ROOT).matches(".*[a-z].*")) {
                return Value.of(number);
            }
        } catch (NumberFormatException ignored) {
            return Value.of(text);
        }
        return Value.of(text);
    }
}
