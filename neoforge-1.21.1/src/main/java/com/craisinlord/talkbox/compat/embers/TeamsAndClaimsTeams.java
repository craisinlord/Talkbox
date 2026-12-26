package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.team.Teams;
import dev.tysontheember.embersteamsandclaims.team.Team;
import dev.tysontheember.embersteamsandclaims.team.TeamStore;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.MinecraftServer;

final class TeamsAndClaimsTeams implements Teams.Provider {
    @Override
    public Optional<String> teamOf(UUID player) {
        return team(store -> store.get(store.teamIdOf(player))).map(team -> team.id().toString());
    }

    @Override
    public List<UUID> members(String team) {
        UUID id;
        try {
            id = UUID.fromString(team);
        } catch (IllegalArgumentException e) {
            return List.of();
        }
        return team(store -> store.get(id)).map(found -> List.copyOf(found.members().keySet())).orElse(List.of());
    }

    private static Optional<Team> team(Function<TeamStore, Team> lookup) {
        MinecraftServer server = Talkbox.runtime().server().orElse(null);
        if (server == null) {
            return Optional.empty();
        }
        TeamStore store = TeamStore.get(server);
        if (store == null) {
            return Optional.empty();
        }
        Team team = lookup.apply(store);
        return team == null || team.personal() ? Optional.empty() : Optional.of(team);
    }
}
