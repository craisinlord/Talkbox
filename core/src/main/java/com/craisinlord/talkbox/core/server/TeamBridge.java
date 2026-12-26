package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.relationship.state.RelationshipSection;
import com.craisinlord.talkbox.core.relationship.state.RelationshipState;
import com.craisinlord.talkbox.core.relationship.state.TeamRelationships;
import com.craisinlord.talkbox.core.state.store.GlobalState;
import com.craisinlord.talkbox.core.state.store.VariableStore;
import com.craisinlord.talkbox.core.team.TeamDeparture;
import com.craisinlord.talkbox.core.team.TeamMembership;
import com.craisinlord.talkbox.core.team.TeamVariables;
import com.craisinlord.talkbox.core.team.Teams;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class TeamBridge implements ServerService {
    static final String SHARED_RELATIONSHIPS = "teamRelationships";
    private static final String SOLO = "";

    private final TalkboxServer server;

    TeamBridge(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "teams";
    }

    void tick() {
        for (OnlinePlayer player : new ArrayList<>(server.onlineStates())) {
            sync(player);
        }
    }

    Set<UUID> online(UUID player) {
        Set<UUID> found = new LinkedHashSet<>();
        found.add(player);
        Teams.GLOBAL.teamOf(player).ifPresent(team -> {
            for (UUID member : Teams.GLOBAL.members(team)) {
                if (server.online(member).isPresent()) {
                    found.add(member);
                }
            }
        });
        return found;
    }

    Set<UUID> sharingRelationships(UUID player) {
        return sharesRelationships() ? online(player) : Set.of(player);
    }

    RelationshipState relationshipValues(OnlinePlayer player) {
        return relationshipValues(player, relationshipTeam(player.id()));
    }

    void relationshipsChanged(OnlinePlayer player) {
        player.state().markDirty();
        if (!relationshipTeam(player.id()).isEmpty()) {
            global().markDirty();
        }
    }

    void sync(OnlinePlayer player) {
        TeamMembership before = player.state().sections().get(TeamMembership.SECTION);
        String team = Teams.GLOBAL.teamOf(player.id()).orElse(SOLO);
        TeamMembership now = new TeamMembership(team, sharesRelationships() ? team : SOLO);
        if (now.equals(before)) {
            return;
        }
        if (!before.variables().equals(now.variables())) {
            moveVariables(player, before.variables(), now.variables());
        }
        if (!before.relationships().equals(now.relationships())) {
            moveRelationships(player, before.relationships(), now.relationships());
        }
        player.state().sections().put(TeamMembership.SECTION, now);
        server.storage().saveShared();
        for (UUID member : online(player.id())) {
            refresh(member);
            server.relationships().resync(member);
        }
    }

    void refresh(UUID player) {
        server.npcViews().markDirty(player);
        server.online(player).ifPresent(OnlinePlayer::markMarkersDirty);
    }

    private void moveVariables(OnlinePlayer player, String from, String to) {
        TeamDeparture left = player.state().sections().get(TeamDeparture.SECTION);
        if (from.isEmpty() && left.variables().team().equals(to)) {
            TeamVariables.dropUnchanged(player.state().variables(), SOLO, left.variables().values());
        }
        player.state().sections().put(TeamDeparture.SECTION, left.withVariables(to.isEmpty() && stillExists(from)
                ? new TeamDeparture.Copy(from, TeamVariables.owned(global().variables(), from)) : TeamDeparture.Copy.NONE));
        TeamVariables.merge(variables(player, from), from, variables(player, to), to);
        if (from.isEmpty()) {
            TeamVariables.clear(player.state().variables(), SOLO);
        }
    }

    private void moveRelationships(OnlinePlayer player, String from, String to) {
        RelationshipState source = relationshipValues(player, from);
        TeamDeparture left = player.state().sections().get(TeamDeparture.SECTION);
        if (from.isEmpty() && left.relationships().team().equals(to)) {
            TeamDeparture.dropUnchanged(source, left.relationships().values());
        }
        player.state().sections().put(TeamDeparture.SECTION, left.withRelationships(to.isEmpty() && stillExists(from)
                ? new TeamDeparture.Copy(from, TeamDeparture.valuesOf(source)) : TeamDeparture.Copy.NONE));
        boolean copy = to.isEmpty() || Teams.GLOBAL.members(to).equals(List.of(player.id()));
        relationshipValues(player, to).mergeValues(source,
                npc -> copy ? Double.NEGATIVE_INFINITY : server.content().relationships().npc(npc).start(),
                faction -> copy ? Double.NEGATIVE_INFINITY
                        : server.content().relationships().faction(faction).map(found -> found.start()).orElse(0.0));
        if (from.isEmpty()) {
            source.clearValues();
        }
        player.state().markDirty();
        global().markDirty();
    }

    private static boolean stillExists(String team) {
        return !Teams.GLOBAL.members(team).isEmpty();
    }

    private VariableStore variables(OnlinePlayer player, String team) {
        return team.isEmpty() ? player.state().variables() : global().variables();
    }

    private RelationshipState relationshipValues(OnlinePlayer player, String team) {
        return team.isEmpty() ? player.state().sections().get(RelationshipSection.SECTION) : global().sections().get(TeamRelationships.SECTION).of(team);
    }

    private String relationshipTeam(UUID player) {
        return sharesRelationships() ? Teams.GLOBAL.teamOf(player).orElse(SOLO) : SOLO;
    }

    private boolean sharesRelationships() {
        return server.config().features().isEnabled(SHARED_RELATIONSHIPS);
    }

    private GlobalState global() {
        return server.storage().global();
    }
}
