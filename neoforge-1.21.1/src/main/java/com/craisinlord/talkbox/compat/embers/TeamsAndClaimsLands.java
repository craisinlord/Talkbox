package com.craisinlord.talkbox.compat.embers;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.construct.Lands;
import com.craisinlord.talkbox.mc.McIds;
import dev.tysontheember.embersteamsandclaims.claim.Claim;
import dev.tysontheember.embersteamsandclaims.claim.ClaimStore;
import dev.tysontheember.embersteamsandclaims.team.Team;
import dev.tysontheember.embersteamsandclaims.team.TeamStore;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

final class TeamsAndClaimsLands implements Lands.Provider {
    @Override
    public boolean claimed(TbId dimension, int chunkX, int chunkZ) {
        return owner(dimension, chunkX, chunkZ) != null;
    }

    @Override
    public boolean mayBuild(TbId dimension, int chunkX, int chunkZ, UUID player) {
        UUID owner = owner(dimension, chunkX, chunkZ);
        MinecraftServer server = Talkbox.runtime().server().orElse(null);
        if (owner == null || server == null) {
            return true;
        }
        TeamStore teams = TeamStore.get(server);
        Team team = teams.get(owner);
        return owner.equals(teams.teamIdOf(player)) || team != null && (team.isMember(player) || team.trusted().contains(player));
    }

    private static UUID owner(TbId dimension, int chunkX, int chunkZ) {
        MinecraftServer server = Talkbox.runtime().server().orElse(null);
        Claim claim = server == null ? null : ClaimStore.get(server).get(McIds.toLocation(dimension), new ChunkPos(chunkX, chunkZ));
        UUID owner = claim == null ? null : claim.occupant(System.currentTimeMillis());
        return TeamStore.SERVER.equals(owner) ? null : owner;
    }
}
