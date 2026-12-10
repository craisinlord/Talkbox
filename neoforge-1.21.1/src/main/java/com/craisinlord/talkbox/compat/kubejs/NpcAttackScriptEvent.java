package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.core.api.event.NpcAttackEvent;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class NpcAttackScriptEvent implements KubeEvent {
    private final NpcAttackEvent attack;

    NpcAttackScriptEvent(NpcAttackEvent attack) {
        this.attack = attack;
    }

    public String getEvent() {
        return ScriptPlayers.text(attack.event());
    }

    public String getNpc() {
        return ScriptPlayers.text(attack.npc());
    }

    public Entity getAttacker() {
        return ScriptPlayers.entity(attack.attacker());
    }

    public Entity getTarget() {
        return ScriptPlayers.entity(attack.target());
    }

    public String getTargetType() {
        return ScriptPlayers.text(attack.targetType());
    }

    public String getRole() {
        return attack.role();
    }

    public String getSide() {
        return attack.side();
    }

    public ServerPlayer getLeader() {
        return ScriptPlayers.online(attack.leader().orElse(null));
    }

    public String getBattle() {
        return ScriptPlayers.text(attack.battle().orElse(null));
    }

    public boolean isHandled() {
        return attack.handled();
    }

    public void handle() {
        attack.handle();
    }
}
