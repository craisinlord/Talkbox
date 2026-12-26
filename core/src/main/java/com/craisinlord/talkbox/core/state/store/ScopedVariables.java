package com.craisinlord.talkbox.core.state.store;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.Variables;
import com.craisinlord.talkbox.core.team.Teams;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.village.VillageLink;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ScopedVariables implements Variables {
    private final PlayerState player;
    private final GlobalState global;
    private final TbId npc;
    private final Map<String, Value> session;
    private final VillageLink village;

    private ScopedVariables(PlayerState player, GlobalState global, TbId npc, Map<String, Value> session, VillageLink village) {
        this.player = Objects.requireNonNull(player, "player");
        this.global = Objects.requireNonNull(global, "global");
        this.npc = npc;
        this.session = Objects.requireNonNull(session, "session");
        this.village = Objects.requireNonNull(village, "village");
    }

    public static ScopedVariables forPlayer(PlayerState player, GlobalState global, Map<String, Value> session) {
        return new ScopedVariables(player, global, null, session, VillageLink.NONE);
    }

    public static ScopedVariables forNpc(PlayerState player, GlobalState global, TbId npc, Map<String, Value> session) {
        return new ScopedVariables(player, global, Objects.requireNonNull(npc, "npc"), session, VillageLink.NONE);
    }

    public ScopedVariables withNpc(TbId otherNpc) {
        return new ScopedVariables(player, global, otherNpc, session, village);
    }

    public ScopedVariables withVillage(VillageLink link) {
        return new ScopedVariables(player, global, npc, session, link);
    }

    public Optional<Village> village() {
        return village.village();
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
            case VILLAGE:
                return village.village().flatMap(home -> global.variables().find(home.variable(name)));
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
            case VILLAGE:
                village.village().ifPresentOrElse(home -> global.variables().set(home.variable(name), value), () -> village.missed(ref.toString()));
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
            case VILLAGE:
                village.village().ifPresent(home -> global.variables().remove(home.variable(name)));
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
