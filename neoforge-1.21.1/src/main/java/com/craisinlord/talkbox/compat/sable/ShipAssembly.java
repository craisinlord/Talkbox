package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.server.McPieces;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

final class ShipAssembly {
    static final int MAX_BLOCKS = 100_000;
    private static final String PALETTES = "palettes";
    private static final TagKey<EntityType<?>> RETAINED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("sable", "retain_in_sub_level"));
    private static volatile Field palettes;

    private ShipAssembly() {}

    static AbilityHooks.Assembly assemble(ServerLevel level, StructurePiece piece, String name, Moorings moorings) {
        TbId template = McPieces.templateOf(piece);
        if (!(piece instanceof PoolElementStructurePiece) || template == null) {
            return failed("That structure piece has no template to assemble.");
        }
        return assemble(level, List.of(piece), piece.getBoundingBox(), template.toString(), name, moorings);
    }

    static AbilityHooks.Assembly assemble(ServerLevel level, List<StructurePiece> pieces, BoundingBox area, String label, String name, Moorings moorings) {
        return build(level, pieces, area, label, name, moorings).result();
    }

    record Built(AbilityHooks.Assembly result, ServerSubLevel ship, int blocks) {}

    static Built build(ServerLevel level, List<StructurePiece> pieces, BoundingBox area, String label, String name, Moorings moorings) {
        Set<BlockPos> found = new LinkedHashSet<>();
        for (StructurePiece piece : pieces) {
            TbId template = McPieces.templateOf(piece);
            if (!(piece instanceof PoolElementStructurePiece pooled) || template == null) {
                continue;
            }
            Optional<List<BlockPos>> blocks = blocks(level, pooled, template);
            if (blocks.isEmpty()) {
                return new Built(failed("The template " + template + " could not be read."), null, 0);
            }
            found.addAll(blocks.get());
        }
        return build(level, found, fittings(level, area), area, label, name, moorings);
    }

    static Built build(ServerLevel level, Set<BlockPos> found, List<Entity> fittings, BoundingBox area, String label, String name, Moorings moorings) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return new Built(failed("A ship needs a name."), null, 0);
        }
        if (ShipIndex.named(level, trimmed).isPresent()) {
            return new Built(failed("A ship called " + trimmed + " already exists."), null, 0);
        }
        if (found.isEmpty()) {
            return new Built(failed("Nothing of " + label + " is left to assemble."), null, 0);
        }
        if (found.size() > MAX_BLOCKS) {
            return new Built(failed(label + " has " + found.size() + " blocks; ships are limited to " + MAX_BLOCKS + "."), null, 0);
        }
        List<BlockPos> blocks = new ArrayList<>(found);
        List<NpcHandle> aboard = talkboxNpcs(level, area);
        BlockPos anchor = nearest(blocks, area.getCenter());
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks, BoundingBox3i.from(blocks));
        if (ship == null) {
            return new Built(failed("Sable did not assemble " + label + "."), null, 0);
        }
        ship.setName(trimmed);
        for (Entity fitting : fittings) {
            fitting.setPos(ship.logicalPose().transformPositionInverse(fitting.position()));
        }
        moorings.moor(level, ship);
        int homes = RunningServer.get().map(server -> server.moveHomesAboard(aboard)).orElse(0);
        return new Built(new AbilityHooks.Assembly(true, "Assembled " + blocks.size() + " blocks of " + label + " into the ship " + trimmed
                + (homes > 0 ? "; " + homes + " Talkbox NPC home(s) moved aboard." : ".")), ship, blocks.size());
    }

    static List<Entity> fittings(ServerLevel level, BoundingBox box) {
        AABB area = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
        return level.getEntities((Entity) null, area, entity -> entity.getType().is(RETAINED) && !(entity instanceof HangingEntity)
                && !(entity instanceof Player) && !entity.isPassenger());
    }

    static Optional<List<BlockPos>> blocks(ServerLevel level, PoolElementStructurePiece piece, TbId template) {
        Optional<StructureTemplate> loaded = level.getStructureManager().get(McIds.toLocation(template));
        if (loaded.isEmpty()) {
            return Optional.empty();
        }
        List<StructureTemplate.Palette> all = palettes(loaded.get());
        if (all == null || all.isEmpty()) {
            return Optional.empty();
        }
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(piece.getRotation()).setMirror(Mirror.NONE);
        BlockPos origin = piece.getPosition();
        List<BlockPos> found = new ArrayList<>();
        for (StructureTemplate.StructureBlockInfo info : settings.getRandomPalette(all, origin).blocks()) {
            if (skipped(info.state())) {
                continue;
            }
            BlockPos at = StructureTemplate.calculateRelativePosition(settings, info.pos()).offset(origin);
            if (!level.getBlockState(at).isAir()) {
                found.add(at.immutable());
            }
        }
        return Optional.of(found);
    }

    private static boolean skipped(BlockState state) {
        return state.isAir() || state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.STRUCTURE_BLOCK);
    }

    @SuppressWarnings("unchecked")
    private static List<StructureTemplate.Palette> palettes(StructureTemplate template) {
        try {
            Field field = palettes;
            if (field == null) {
                field = StructureTemplate.class.getDeclaredField(PALETTES);
                field.setAccessible(true);
                palettes = field;
            }
            return (List<StructureTemplate.Palette>) field.get(template);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Talkbox.LOGGER.warn("Talkbox could not read structure template blocks: {}", e.toString());
            return null;
        }
    }

    private static List<NpcHandle> talkboxNpcs(ServerLevel level, BoundingBox box) {
        AABB area = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 2, box.maxZ() + 1);
        List<NpcHandle> handles = new ArrayList<>();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area)) {
            Talkbox.runtime().bindings().handle(entity).ifPresent(handles::add);
        }
        return handles;
    }

    private static BlockPos nearest(List<BlockPos> blocks, BlockPos center) {
        BlockPos best = blocks.get(0);
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : blocks) {
            double distance = pos.distSqr(center);
            if (distance < bestDistance) {
                best = pos;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static AbilityHooks.Assembly failed(String message) {
        return new AbilityHooks.Assembly(false, message);
    }
}
