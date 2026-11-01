package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import com.craisinlord.talkbox.core.api.event.ConversationStartedEvent;
import com.craisinlord.talkbox.core.api.event.NodeReachedEvent;
import com.craisinlord.talkbox.core.api.event.QuestChangeKind;
import com.craisinlord.talkbox.core.api.event.QuestChangedEvent;
import com.craisinlord.talkbox.core.api.event.TalkboxListener;
import com.craisinlord.talkbox.core.platform.TbLog;
import dev.tysontheember.embersquesting.server.QuestApi;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

final class EmbersTalkListener implements TalkboxListener {
    private final TbLog log;

    EmbersTalkListener(TbLog log) {
        this.log = Objects.requireNonNull(log, "log");
    }

    @Override
    public void conversationStarted(ConversationStartedEvent event) {
        ConversationInfo conversation = event.conversation();
        conversation.npcId().flatMap(EmbersIds::talkTask).ifPresent(id -> advance(conversation.player(), id));
    }

    @Override
    public void nodeReached(NodeReachedEvent event) {
        ConversationInfo conversation = event.conversation();
        String node = event.node();
        conversation.dialogueId().flatMap(dialogue -> EmbersIds.nodeTask(dialogue, node)).ifPresent(id -> advance(conversation.player(), id));
    }

    @Override
    public void questChanged(QuestChangedEvent event) {
        UUID player = event.player();
        TbId quest = event.quest();
        QuestChangeKind kind = event.kind();
        if (kind == QuestChangeKind.TURNED_IN || kind == QuestChangeKind.FAILED || kind == QuestChangeKind.ABANDONED
                || kind == QuestChangeKind.STARTED) {
            EmbersIds.questTask(quest, kind).ifPresent(id -> advance(player, id));
        }
    }

    private void advance(UUID player, String customId) {
        Optional<ServerPlayer> online = EmbersIntegration.player(player);
        if (online.isEmpty()) {
            return;
        }
        try {
            QuestApi.progress(online.get(), customId, 1L);
        } catch (IllegalArgumentException e) {
            log.debug("Ember's Questing rejected custom task id " + customId + ": " + e.getMessage());
        }
    }
}
