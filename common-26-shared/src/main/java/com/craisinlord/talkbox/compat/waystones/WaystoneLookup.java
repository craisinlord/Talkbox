package com.craisinlord.talkbox.compat.waystones;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import java.util.Optional;
import java.util.UUID;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class WaystoneLookup implements AbilityHooks.Waystones {
    @Override
    public Optional<Vec3> near(ServerLevel level, Vec3 pos, double radius) {
        double limit = radius * radius;
        return WaystonesAPI.getAllWaystones(level.getServer()).stream()
                .filter(Waystone::isValid)
                .filter(waystone -> waystone.getDimension().equals(level.dimension()))
                .map(waystone -> Vec3.atBottomCenterOf(waystone.getPos()))
                .filter(at -> at.distanceToSqr(pos) <= limit)
                .min((a, b) -> Double.compare(a.distanceToSqr(pos), b.distanceToSqr(pos)));
    }

    int activated(UUID player, String name) {
        MinecraftServer server = Talkbox.runtime().server().orElse(null);
        if (server == null) {
            return 0;
        }
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online == null) {
            return 0;
        }
        return (int) WaystonesAPI.getActivatedWaystones(online).stream()
                .filter(Waystone::isValid)
                .filter(waystone -> name == null || name.isBlank() || waystone.getName().getString().equalsIgnoreCase(name.strip()))
                .count();
    }
}
