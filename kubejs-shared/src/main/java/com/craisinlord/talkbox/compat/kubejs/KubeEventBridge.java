package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.event.ChoiceMadeEvent;
import com.craisinlord.talkbox.core.api.event.ConversationEndedEvent;
import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import com.craisinlord.talkbox.core.api.event.ConversationStartedEvent;
import com.craisinlord.talkbox.core.api.event.NodeReachedEvent;
import com.craisinlord.talkbox.core.api.event.NpcAttackEvent;
import com.craisinlord.talkbox.core.api.event.QuestChangeKind;
import com.craisinlord.talkbox.core.api.event.QuestChangedEvent;
import com.craisinlord.talkbox.core.api.event.TalkboxListener;
import dev.latvian.mods.kubejs.event.EventHandler;
import java.util.UUID;
import java.util.function.Supplier;

final class KubeEventBridge implements TalkboxListener {
    @Override
    public void conversationStarted(ConversationStartedEvent event) {
        ConversationInfo conversation = event.conversation();
        post(TalkboxKubeEvents.CONVERSATION_STARTED, () -> ScriptEventData.conversation(conversation));
    }

    @Override
    public void nodeReached(NodeReachedEvent event) {
        ConversationInfo conversation = event.conversation();
        String node = event.node();
        post(TalkboxKubeEvents.NODE_REACHED, () -> ScriptEventData.conversation(conversation).withNode(node));
    }

    @Override
    public void choiceMade(ChoiceMadeEvent event) {
        ConversationInfo conversation = event.conversation();
        String choice = event.choice();
        post(TalkboxKubeEvents.CHOICE_MADE, () -> ScriptEventData.conversation(conversation).withChoice(choice));
    }

    @Override
    public void conversationEnded(ConversationEndedEvent event) {
        ConversationInfo conversation = event.conversation();
        String reason = event.reason();
        post(TalkboxKubeEvents.CONVERSATION_ENDED, () -> ScriptEventData.conversation(conversation).withReason(reason));
    }

    @Override
    public void questChanged(QuestChangedEvent event) {
        UUID player = event.player();
        TbId quest = event.quest();
        QuestChangeKind kind = event.kind();
        post(TalkboxKubeEvents.QUEST_CHANGED, () -> ScriptEventData.quest(player, ScriptPlayers.text(quest), kind == null ? "" : kind.key()));
    }

    @Override
    public void npcAttack(NpcAttackEvent event) {
        if (TalkboxKubeEvents.NPC_ATTACK.hasListeners()) {
            TalkboxKubeEvents.NPC_ATTACK.post(new NpcAttackScriptEvent(event));
        }
    }

    private static void post(EventHandler handler, Supplier<ScriptEventData> data) {
        if (handler.hasListeners()) {
            handler.post(new TalkboxScriptEvent(data.get()));
        }
    }
}
