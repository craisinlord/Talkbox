package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.mc.McIds;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public final class McStructures {
    private static final String DEFAULT_NAMESPACE = "minecraft";

    private McStructures() {}

    public static Optional<StructureFrame> frameAt(ServerPlayer player, String selector) {
        ServerLevel level = player.level();
        BlockPos pos = player.blockPosition();
        Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Optional<Predicate<Structure>> wanted = wanted(registry, selector);
        if (wanted.isEmpty()) {
            return Optional.empty();
        }
        StructureStart best = null;
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            if (!wanted.get().test(structure)) {
                continue;
            }
            StructureStart start = level.structureManager().getStructureAt(pos, structure);
            if (!start.getPieces().isEmpty() && (best == null || volume(start.getBoundingBox()) < volume(best.getBoundingBox()))) {
                best = start;
            }
        }
        return Optional.ofNullable(best).map(McStructures::frame);
    }

    private static Optional<Predicate<Structure>> wanted(Registry<Structure> registry, String selector) {
        if (selector == null || selector.isEmpty()) {
            return Optional.of(structure -> true);
        }
        boolean tag = selector.startsWith("#");
        return McIds.parse(tag ? selector.substring(1) : selector, DEFAULT_NAMESPACE).map(McIds::toLocation).map(id -> {
            if (tag) {
                TagKey<Structure> key = TagKey.create(Registries.STRUCTURE, id);
                return structure -> registry.wrapAsHolder(structure).is(key);
            }
            return structure -> id.equals(registry.getKey(structure));
        });
    }

    private static StructureFrame frame(StructureStart start) {
        BoundingBox box = start.getBoundingBox();
        Rotation rotation = start.getPieces().isEmpty() ? null : start.getPieces().get(0).getRotation();
        return StructureFrame.fromBox(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1, quarterTurns(rotation));
    }

    private static int quarterTurns(Rotation rotation) {
        if (rotation == null) {
            return 0;
        }
        switch (rotation) {
            case CLOCKWISE_90:
                return 1;
            case CLOCKWISE_180:
                return 2;
            case COUNTERCLOCKWISE_90:
                return 3;
            default:
                return 0;
        }
    }

    private static long volume(BoundingBox box) {
        return (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
    }
}
