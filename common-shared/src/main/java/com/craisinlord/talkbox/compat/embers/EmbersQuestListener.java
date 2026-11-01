package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import com.craisinlord.talkbox.core.platform.TbLog;
import dev.tysontheember.embersquesting.quest.FailTrigger;
import dev.tysontheember.embersquesting.quest.Quest;
import dev.tysontheember.embersquesting.reward.CustomReward;
import dev.tysontheember.embersquesting.server.QuestEvents;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

final class EmbersQuestListener implements QuestEvents.Listener {
    private final TbLog log;

    EmbersQuestListener(TbLog log) {
        this.log = Objects.requireNonNull(log, "log");
    }

    @Override
    public void completed(ServerPlayer player, UUID owner, Quest quest) {
        refresh(player);
    }

    @Override
    public void unlocked(ServerPlayer player, UUID owner, Quest quest) {
        refresh(player);
    }

    @Override
    public void accepted(ServerPlayer player, UUID owner, Quest quest) {
        refresh(player);
    }

    @Override
    public void abandoned(ServerPlayer player, UUID owner, Quest quest) {
        refresh(player);
    }

    @Override
    public void failed(ServerPlayer player, UUID owner, Quest quest, FailTrigger trigger) {
        refresh(player);
    }

    @Override
    public boolean handles(CustomReward reward) {
        return EmbersIds.reward(reward.id()).isPresent();
    }

    @Override
    public boolean customReward(ServerPlayer player, CustomReward reward) {
        Optional<EmbersIds.RewardOp> op = EmbersIds.reward(reward.id());
        if (op.isEmpty() || player == null) {
            return false;
        }
        UUID id = player.getUUID();
        Runnable apply = () -> {
            if (!op.get().apply(id)) {
                log.warn("Ember's Questing reward " + reward.id() + " could not change Talkbox variable " + op.get().variable());
            }
        };
        if (!TalkboxServerApi.whenLoaded(id, apply)) {
            log.warn("Ember's Questing reward " + reward.id() + " could not be given: the player is not online");
        }
        return true;
    }

    private static void refresh(ServerPlayer player) {
        if (player == null) {
            TalkboxServerApi.refreshAllMarkers();
        } else {
            TalkboxServerApi.refreshMarkers(player.getUUID());
        }
    }
}
