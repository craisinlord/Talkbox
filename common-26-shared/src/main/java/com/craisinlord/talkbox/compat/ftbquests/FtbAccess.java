package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import com.craisinlord.talkbox.core.api.Value;
import de.marhali.json5.Json5Element;
import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftbquests.quest.QuestObjectBase;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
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
        AtomicReference<T> result = new AtomicReference<>(fallback);
        ServerQuestFile.ifExists(file -> {
            if (!file.isValid()) {
                return;
            }
            file.getTeamData(player.get()).ifPresent(team -> {
                T value = call.apply(file, team);
                if (value != null) {
                    result.set(value);
                }
            });
        });
        return result.get();
    }

    static long parseId(String code) {
        if (code == null || code.isBlank()) {
            return 0L;
        }
        return QuestObjectBase.parseCodeString(code.trim());
    }

    static String string(Json5Object data, String key) {
        if (!data.has(key)) {
            return "";
        }
        Json5Element element = data.get(key);
        return element != null && element.isJson5Primitive() ? element.getAsString() : "";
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
