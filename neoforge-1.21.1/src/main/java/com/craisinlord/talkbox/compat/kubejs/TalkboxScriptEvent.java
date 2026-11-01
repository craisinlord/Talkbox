package com.craisinlord.talkbox.compat.kubejs;

import dev.latvian.mods.kubejs.event.KubeEvent;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

public final class TalkboxScriptEvent implements KubeEvent {
    private final ScriptEventData data;

    TalkboxScriptEvent(ScriptEventData data) {
        this.data = data;
    }

    public ServerPlayer getPlayer() {
        return ScriptPlayers.online(data.player());
    }

    public UUID getPlayerId() {
        return data.player();
    }

    public String getSession() {
        return data.session();
    }

    public String getNpc() {
        return data.npc();
    }

    public String getDialogue() {
        return data.dialogue();
    }

    public String getNode() {
        return data.node();
    }

    public String getChoice() {
        return data.choice();
    }

    public String getReason() {
        return data.reason();
    }

    public String getQuest() {
        return data.quest();
    }

    public String getKind() {
        return data.kind();
    }
}
