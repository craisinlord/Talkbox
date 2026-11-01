package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import com.craisinlord.talkbox.core.api.event.ConversationStartedEvent;
import com.craisinlord.talkbox.core.api.event.NodeReachedEvent;
import com.craisinlord.talkbox.core.api.event.TalkboxListener;
import dev.ftb.mods.ftbquests.quest.task.Task;

final class TalkTaskListener implements TalkboxListener {
    @Override
    public void conversationStarted(ConversationStartedEvent event) {
        ConversationInfo conversation = event.conversation();
        advance(conversation, null);
    }

    @Override
    public void nodeReached(NodeReachedEvent event) {
        ConversationInfo conversation = event.conversation();
        String node = event.node();
        if (node != null && !node.isEmpty()) {
            advance(conversation, node);
        }
    }

    private static void advance(ConversationInfo conversation, String node) {
        FtbAccess.withTeam(conversation.player(), (file, team) -> {
            for (Task task : file.getAllTasks()) {
                if (task instanceof TalkToNpcTask talk
                        && talk.matches(conversation.npc(), conversation.dialogue(), node)
                        && !team.isCompleted(task)
                        && team.canStartTasks(task.getQuest())) {
                    team.setProgress(task, task.getMaxProgress());
                }
            }
            return Boolean.TRUE;
        }, Boolean.FALSE);
    }
}
