package com.craisinlord.talkbox.core.client.npc;

import com.craisinlord.talkbox.core.bark.client.ClientBark;
import com.craisinlord.talkbox.core.bark.client.ClientBarkModel;
import com.craisinlord.talkbox.core.client.conversation.ConversationView;

public final class NpcSpeech {
    private NpcSpeech() {}

    public static boolean speaking(ConversationView conversation, boolean voicePlaying, ClientBarkModel barks, int entityId, String handle,
            long nowMillis) {
        return lineOf(conversation, entityId) && (voicePlaying || !conversation.lineComplete()) || barking(barks, handle, nowMillis);
    }

    private static boolean lineOf(ConversationView conversation, int entityId) {
        if (!conversation.isActive() || conversation.isClosing() || !conversation.hasLine()) {
            return false;
        }
        Integer speaker = conversation.speakerEntity();
        return speaker != null && speaker == entityId;
    }

    private static boolean barking(ClientBarkModel barks, String handle, long nowMillis) {
        if (barks.activeCount() == 0 || !barks.showBarks()) {
            return false;
        }
        for (ClientBark bark : barks.active()) {
            if (bark.show().npc().handle().equals(handle) && !bark.isExpired(nowMillis)) {
                return bark.revealedCount(nowMillis) < bark.schedule().length();
            }
        }
        return false;
    }
}
