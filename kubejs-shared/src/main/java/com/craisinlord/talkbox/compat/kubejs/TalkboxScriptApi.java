package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import com.craisinlord.talkbox.core.api.Value;
import java.util.Optional;
import java.util.UUID;

public final class TalkboxScriptApi {
    public static final TalkboxScriptApi INSTANCE = new TalkboxScriptApi();

    private TalkboxScriptApi() {}

    public boolean isRunning() {
        return TalkboxServerApi.isRunning();
    }

    public Object variable(Object player, String name) {
        UUID id = ScriptPlayers.uuid(player);
        if (id == null || name == null) {
            return null;
        }
        return unwrap(TalkboxServerApi.variable(id, name));
    }

    public Object npcVariable(Object player, String npc, String name) {
        UUID id = ScriptPlayers.uuid(player);
        TbId npcId = ScriptPlayers.id(npc);
        if (id == null || npcId == null || name == null) {
            return null;
        }
        return unwrap(TalkboxServerApi.npcVariable(id, npcId, name));
    }

    public boolean setVariable(Object player, String name, Object value) {
        UUID id = ScriptPlayers.uuid(player);
        return id != null && name != null && TalkboxServerApi.setVariable(id, name, wrap(value));
    }

    public boolean setNpcVariable(Object player, String npc, String name, Object value) {
        UUID id = ScriptPlayers.uuid(player);
        TbId npcId = ScriptPlayers.id(npc);
        return id != null && npcId != null && name != null && TalkboxServerApi.setNpcVariable(id, npcId, name, wrap(value));
    }

    public boolean addToVariable(Object player, String name, double delta) {
        UUID id = ScriptPlayers.uuid(player);
        return id != null && name != null && TalkboxServerApi.addToVariable(id, name, delta);
    }

    public boolean flag(Object player, String name) {
        UUID id = ScriptPlayers.uuid(player);
        return id != null && name != null && TalkboxServerApi.flag(id, name);
    }

    public boolean setFlag(Object player, String name, boolean on) {
        UUID id = ScriptPlayers.uuid(player);
        return id != null && name != null && TalkboxServerApi.setFlag(id, name, on);
    }

    public boolean startDialogue(Object player, String dialogue) {
        return startDialogue(player, dialogue, null);
    }

    public boolean startDialogue(Object player, String dialogue, String node) {
        UUID id = ScriptPlayers.uuid(player);
        TbId dialogueId = ScriptPlayers.id(dialogue);
        String start = node == null || node.isBlank() ? null : node;
        return id != null && dialogueId != null && TalkboxServerApi.startDialogue(id, dialogueId, start);
    }

    public boolean postQuestEvent(Object player, String quest, String key) {
        return postQuestEvent(player, quest, key, 1);
    }

    public boolean postQuestEvent(Object player, String quest, String key, int amount) {
        UUID id = ScriptPlayers.uuid(player);
        TbId questId = ScriptPlayers.id(quest);
        TbId keyId = ScriptPlayers.id(key);
        return id != null && questId != null && keyId != null && TalkboxServerApi.postQuestEvent(id, questId, keyId, amount);
    }

    public String talkingTo(Object player) {
        UUID id = ScriptPlayers.uuid(player);
        if (id == null) {
            return null;
        }
        return TalkboxServerApi.talkingTo(id).map(TbId::toString).orElse(null);
    }

    public boolean isTalking(Object player) {
        return talkingTo(player) != null;
    }

    private static Object unwrap(Optional<Value> value) {
        if (value.isEmpty()) {
            return null;
        }
        Value found = value.get();
        if (found instanceof Value.Num num) {
            return num.value();
        }
        if (found instanceof Value.Bool bool) {
            return bool.value();
        }
        return found.asString();
    }

    private static Value wrap(Object value) {
        if (value instanceof Boolean bool) {
            return Value.of(bool);
        }
        if (value instanceof Number number) {
            return Value.of(number.doubleValue());
        }
        return Value.of(value == null ? "" : value.toString());
    }
}
