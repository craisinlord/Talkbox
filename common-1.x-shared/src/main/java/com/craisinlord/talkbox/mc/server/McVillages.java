package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.craisinlord.talkbox.mc.McIds;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public final class McVillages {
    private McVillages() {}

    public static Optional<Village> at(ServerLevel level, BlockPos pos) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Village best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation id = registry.getKey(structure);
            if (id == null || !registry.wrapAsHolder(structure).is(StructureTags.VILLAGE)) {
                continue;
            }
            for (StructureStart start : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
                BoundingBox box = start.getBoundingBox();
                if (!start.isValid() || pos.getX() < box.minX() || pos.getX() > box.maxX() || pos.getZ() < box.minZ() || pos.getZ() > box.maxZ()) {
                    continue;
                }
                double distance = box.getCenter().distSqr(pos);
                if (distance < bestDistance) {
                    best = new Village(McIds.fromLocation(id), McIds.dimension(level), start.getChunkPos().x, start.getChunkPos().z);
                    bestDistance = distance;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    public static Optional<BoundingBox> area(ServerLevel level, Village village) {
        return start(level, village).map(StructureStart::getBoundingBox);
    }

    private static Optional<StructureStart> start(ServerLevel level, Village village) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(McIds.toLocation(village.structure()));
        ChunkPos home = new ChunkPos(village.chunkX(), village.chunkZ());
        return structure == null ? Optional.empty() : level.structureManager().startsForStructure(SectionPos.of(home, 0), structure).stream()
                .filter(found -> found.isValid() && found.getChunkPos().equals(home)).findFirst();
    }

    public static Optional<PoolElementStructurePiece> piece(ServerLevel level, Village village, String selector, BlockPos near) {
        PieceMatcher matcher;
        try {
            matcher = PieceMatcher.parse(selector);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        StructureStart start = start(level, village).orElse(null);
        if (start == null) {
            return Optional.empty();
        }
        BoundingBox box = start.getBoundingBox();
        BlockPos from = near != null && near.getX() >= box.minX() && near.getX() <= box.maxX() && near.getZ() >= box.minZ() && near.getZ() <= box.maxZ()
                ? near : box.getCenter();
        PoolElementStructurePiece best = null;
        double bestDistance = Double.MAX_VALUE;
        for (StructurePiece piece : start.getPieces()) {
            TbId template = McPieces.templateOf(piece);
            if (!(piece instanceof PoolElementStructurePiece pooled) || !matcher.matches(template)) {
                continue;
            }
            double distance = piece.getBoundingBox().getCenter().distSqr(from);
            if (distance < bestDistance) {
                best = pooled;
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best);
    }
}
