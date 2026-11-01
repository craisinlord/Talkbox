package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.integration.ExternalQuests;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import dev.tysontheember.embersquesting.quest.conditions.CustomConditions;
import dev.tysontheember.embersquesting.server.QuestEvents;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class EmbersIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        ExternalQuests.GLOBAL.register(new EmbersQuestSystem());
        TalkboxEvents.GLOBAL.register(new EmbersTalkListener(log));
        QuestEvents.register(new EmbersQuestListener(log));
        CustomConditions.registerPrefix(EmbersIds.FLAG_CONDITION, (player, id) -> EmbersIds.testFlag(player.getUUID(), id));
        CustomConditions.registerPrefix(EmbersIds.QUEST_CONDITION, (player, id) -> EmbersIds.testQuest(player.getUUID(), id));
    }

    static Optional<MinecraftServer> server() {
        if (!Talkbox.isInitialized()) {
            return Optional.empty();
        }
        return Talkbox.runtime().platform().map(McServerPlatform::server);
    }

    static Optional<ServerPlayer> player(UUID id) {
        if (id == null || !Talkbox.isInitialized()) {
            return Optional.empty();
        }
        return Talkbox.runtime().platform().map(platform -> platform.player(id));
    }
}
