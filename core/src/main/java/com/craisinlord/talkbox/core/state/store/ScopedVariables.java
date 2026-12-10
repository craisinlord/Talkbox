package com.craisinlord.talkbox.core.state.store;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.Variables;
import com.craisinlord.talkbox.core.team.Teams;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ScopedVariables implements Variables {
    private final PlayerState player;
    private final GlobalState global;
    private final TbId npc;
    private final Map<String, Value> session;

    private ScopedVariables(PlayerState player, GlobalState global, TbId npc, Map<String, Value> session) {
        this.player = Objects.requireNonNull(player, "player");
        this.global = Objects.requireNonNull(global, "global");
        this.npc = npc;
        this.session = Objects.requireNonNull(session, "session");
    }

    public static ScopedVariables forPlayer(PlayerState player, GlobalState global, Map<String, Value> session) {
        return new ScopedVariables(player, global, null, session);
    }

    public static ScopedVariables forNpc(PlayerState player, GlobalState global, TbId npc, Map<String, Value> session) {
        return new ScopedVariables(player, global, Objects.requireNonNull(npc, "npc"), session);
    }

    public ScopedVariables withNpc(TbId otherNpc) {
        return new ScopedVariables(player, global, otherNpc, session);
    }

    public Optional<TbId> npc() {
        return Optional.ofNullable(npc);
    }

    private Optional<String> team() {
        return Teams.GLOBAL.teamOf(player.playerId());
    }

    private VariableStore teamStore() {
        return team().isPresent() ? global.variables() : player.variables();
    }

    private String teamKey(String name) {
        return team().map(id -> Teams.key(id, name)).orElseGet(() -> Teams.soloKey(name));
    }

    @Override
    public Optional<Value> find(VariableRef ref) {
        String name = ref.name();
        switch (ref.scope()) {
            case PLAYER:
                return player.variables().find(name);
            case NPC:
                return npc == null ? Optional.empty() : player.findNpc(npc).flatMap(memory -> memory.variables().find(name));
            case TEAM:
                return teamStore().find(teamKey(name));
            case GLOBAL:
                return global.variables().find(name);
            case SESSION:
                return Optional.ofNullable(session.get(name));
            default:
                throw new IllegalStateException("Unhandled scope " + ref.scope());
        }
    }

    @Override
    public void set(VariableRef ref, Value value) {
        Objects.requireNonNull(value, "value");
        String name = ref.name();
        switch (ref.scope()) {
            case PLAYER:
                player.variables().set(name, value);
                break;
            case NPC:
                if (npc != null) {
                    player.npc(npc).variables().set(name, value);
                }
                break;
            case TEAM:
                teamStore().set(teamKey(name), value);
                break;
            case GLOBAL:
                global.variables().set(name, value);
                break;
            case SESSION:
                session.put(name, value);
                break;
            default:
                throw new IllegalStateException("Unhandled scope " + ref.scope());
        }
    }

    @Override
    public void remove(VariableRef ref) {
        String name = ref.name();
        switch (ref.scope()) {
            case PLAYER:
                player.variables().remove(name);
                break;
            case NPC:
                if (npc != null) {
                    player.findNpc(npc).ifPresent(memory -> memory.variables().remove(name));
                }
                break;
            case TEAM:
                teamStore().remove(teamKey(name));
                break;
            case GLOBAL:
                global.variables().remove(name);
                break;
            case SESSION:
                session.remove(name);
                break;
            default:
                throw new IllegalStateException("Unhandled scope " + ref.scope());
        }
    }
}
