package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.core.api.event.ConversationInfo;
import java.util.UUID;

record ScriptEventData(UUID player, String session, String npc, String dialogue, String node, String choice, String reason,
        String quest, String kind) {
    static ScriptEventData conversation(ConversationInfo info) {
        return new ScriptEventData(info.player(), info.session().toString(), ScriptPlayers.text(info.npc()),
                ScriptPlayers.text(info.dialogue()), "", "", "", "", "");
    }

    ScriptEventData withNode(String value) {
        return new ScriptEventData(player, session, npc, dialogue, orEmpty(value), choice, reason, quest, kind);
    }

    ScriptEventData withChoice(String value) {
        return new ScriptEventData(player, session, npc, dialogue, node, orEmpty(value), reason, quest, kind);
    }

    ScriptEventData withReason(String value) {
        return new ScriptEventData(player, session, npc, dialogue, node, choice, orEmpty(value), quest, kind);
    }

    static ScriptEventData quest(UUID player, String quest, String kind) {
        return new ScriptEventData(player, "", "", "", "", "", "", orEmpty(quest), orEmpty(kind));
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }
}
