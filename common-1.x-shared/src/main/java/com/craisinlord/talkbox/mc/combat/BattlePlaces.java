package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.EntityFilter;
import com.craisinlord.talkbox.mc.McIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class BattlePlaces {
    private BattlePlaces() {}

    public static boolean insidePiece(ServerLevel level, BlockPos pos, String selector) {
        if (selector == null || selector.isEmpty()) {
            return false;
        }
        boolean tag = selector.startsWith(EntityFilter.TAG_PREFIX);
        TbId id = TbId.tryParse(tag ? selector.substring(EntityFilter.TAG_PREFIX.length()) : selector, EntityFilter.DEFAULT_NAMESPACE);
        if (id == null) {
            return false;
        }
        ResourceLocation location = McIds.toLocation(id);
        if (tag) {
            return level.structureManager().getStructureWithPieceAt(pos, TagKey.create(Registries.STRUCTURE, location)).isValid();
        }
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(location);
        return structure != null && level.structureManager().getStructureWithPieceAt(pos, structure).isValid();
    }
}
