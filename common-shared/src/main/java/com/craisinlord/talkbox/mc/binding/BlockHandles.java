package com.craisinlord.talkbox.mc.binding;

import com.craisinlord.talkbox.core.state.store.BlockLocation;
import com.craisinlord.talkbox.mc.McIds;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class BlockHandles {
    private BlockHandles() {}

    public record Location(ResourceKey<Level> dimension, BlockPos pos) {}

    public static String of(Level level, BlockPos pos) {
        return of(level.dimension(), pos);
    }

    public static String of(ResourceKey<Level> dimension, BlockPos pos) {
        return com.craisinlord.talkbox.core.server.BlockHandles.format(
                new BlockLocation(McIds.dimension(dimension), pos.getX(), pos.getY(), pos.getZ()));
    }

    public static boolean isBlockHandle(String handle) {
        return com.craisinlord.talkbox.core.server.BlockHandles.parse(handle).isPresent();
    }

    public static Optional<Location> parse(String handle) {
        return com.craisinlord.talkbox.core.server.BlockHandles.parse(handle).map(location -> new Location(
                McIds.key(Registries.DIMENSION, location.dimension()),
                new BlockPos(location.x(), location.y(), location.z())));
    }
}
