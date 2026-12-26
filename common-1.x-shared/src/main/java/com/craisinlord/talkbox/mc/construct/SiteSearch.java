package com.craisinlord.talkbox.mc.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.construct.BuildSite;
import com.craisinlord.talkbox.core.construct.BuildStage;
import com.craisinlord.talkbox.core.construct.Lands;
import com.craisinlord.talkbox.mc.McIds;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class SiteSearch {
    private static final int SPACING = 2;
    private static final int LOOKS_PER_TICK = 20_000;
    private static final int NEW_COLUMNS_PER_TICK = 3_000;
    private static final int PLANT_HEIGHT = 8;
    private static final int TAKEN = Integer.MIN_VALUE;

    private record Candidate(int x, int z, Rotation rotation, BoundingBox shape) {}

    private final ServerLevel level;
    private final TbId dimension;
    private final BuildSite.Find rules;
    private final boolean ignoreClaims;
    private final List<BoundingBox> avoid;
    private final List<Candidate> candidates = new ArrayList<>();
    private final Long2IntOpenHashMap columns = new Long2IntOpenHashMap();
    private final int[] slopes;
    private int pass;
    private int next;
    private int looks;
    private int fresh;

    SiteSearch(ServerLevel level, StructureTemplate template, BuildSite.Find rules, boolean ignoreClaims, BlockPos centre, BoundingBox villageOrNull,
            List<BoundingBox> builds) {
        this.level = level;
        this.dimension = McIds.dimension(level);
        this.rules = rules;
        this.ignoreClaims = ignoreClaims;
        this.slopes = rules.slope() <= 1 ? new int[] {rules.slope()} : new int[] {1, rules.slope()};
        BoundingBox around = villageOrNull == null ? new BoundingBox(centre) : villageOrNull;
        BoundingBox area = new BoundingBox(around.minX() - rules.radius(), level.getMinBuildHeight(), around.minZ() - rules.radius(),
                around.maxX() + rules.radius(), level.getMaxBuildHeight(), around.maxZ() + rules.radius());
        avoid = new ArrayList<>(builds);
        avoid.addAll(pieces(area));
        for (Rotation rotation : rotations()) {
            BoundingBox shape = template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), BlockPos.ZERO);
            for (int x = area.minX(); x + shape.getXSpan() - 1 <= area.maxX(); x += SPACING) {
                for (int z = area.minZ(); z + shape.getZSpan() - 1 <= area.maxZ(); z += SPACING) {
                    if (faces(rotation, centre, x + shape.getXSpan() / 2, z + shape.getZSpan() / 2)) {
                        candidates.add(new Candidate(x, z, rotation, shape));
                    }
                }
            }
        }
        candidates.sort(Comparator.comparingLong(spot -> {
            long dx = spot.x + spot.shape.getXSpan() / 2 - centre.getX();
            long dz = spot.z + spot.shape.getZSpan() / 2 - centre.getZ();
            return dx * dx + dz * dz;
        }));
    }

    private Rotation[] rotations() {
        return rules.front() == null ? new Rotation[] {Rotation.NONE, Rotation.CLOCKWISE_90} : Rotation.values();
    }

    private boolean faces(Rotation rotation, BlockPos centre, int x, int z) {
        if (rules.front() == null) {
            return true;
        }
        int dx = centre.getX() - x;
        int dz = centre.getZ() - z;
        Direction wanted = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Direction.EAST : Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
        return rotation.rotate(Direction.valueOf(rules.front().name())) == wanted;
    }

    private List<BoundingBox> pieces(BoundingBox area) {
        Set<StructureStart> starts = new HashSet<>();
        for (int x = area.minX() >> 4; x <= area.maxX() >> 4; x++) {
            for (int z = area.minZ() >> 4; z <= area.maxZ() >> 4; z++) {
                if (level.hasChunk(x, z)) {
                    starts.addAll(level.structureManager().startsForStructure(new ChunkPos(x, z), structure -> true));
                }
            }
        }
        return starts.stream().filter(StructureStart::isValid).flatMap(start -> start.getPieces().stream()).map(StructurePiece::getBoundingBox).toList();
    }

    Optional<BuildStage.Place> tick() {
        looks = LOOKS_PER_TICK;
        fresh = NEW_COLUMNS_PER_TICK;
        while (pass < slopes.length) {
            while (next < candidates.size()) {
                if (looks <= 0 || fresh <= 0) {
                    return Optional.empty();
                }
                BuildStage.Place place = test(candidates.get(next), slopes[pass]);
                if (place != null) {
                    return Optional.of(place);
                }
                if (fresh > 0) {
                    next++;
                }
            }
            pass++;
            next = 0;
        }
        return Optional.of(BuildStage.Place.problem("there is no free, level place nearby"));
    }

    private BuildStage.Place test(Candidate spot, int slope) {
        int width = spot.shape.getXSpan();
        int depth = spot.shape.getZSpan();
        int first = column(spot.x, spot.z);
        looks--;
        if (first == TAKEN) {
            return null;
        }
        for (int corner = 1; corner < 4; corner++) {
            int height = column(spot.x + (corner & 1) * (width - 1), spot.z + (corner >> 1) * (depth - 1));
            looks--;
            if (height == TAKEN || Math.abs(height - first) > slope * 2) {
                return null;
            }
        }
        int[] heights = new int[width * depth];
        int count = 0;
        for (int x = -rules.gap(); x < width + rules.gap(); x++) {
            for (int z = -rules.gap(); z < depth + rules.gap(); z++) {
                int height = column(spot.x + x, spot.z + z);
                looks--;
                if (height == TAKEN) {
                    return null;
                }
                if (x >= 0 && z >= 0 && x < width && z < depth) {
                    heights[count++] = height;
                }
            }
        }
        Arrays.sort(heights);
        int ground = heights[heights.length / 2];
        int floor = ground - rules.sink();
        if (ground - heights[0] > slope || heights[heights.length - 1] - ground > slope || floor <= level.getMinBuildHeight()
                || floor + spot.shape.getYSpan() > level.getMaxBuildHeight()) {
            return null;
        }
        int foundation = Math.max(0, floor - heights[0]);
        BoundingBox room = new BoundingBox(spot.x - rules.gap(), floor - foundation, spot.z - rules.gap(), spot.x + width - 1 + rules.gap(),
                floor + spot.shape.getYSpan() - 1, spot.z + depth - 1 + rules.gap());
        if (avoid.stream().anyMatch(room::intersects) || !ignoreClaims && claimed(spot, width, depth)) {
            return null;
        }
        BlockPos origin = new BlockPos(spot.x - spot.shape.minX(), floor - spot.shape.minY(), spot.z - spot.shape.minZ());
        return new BuildStage.Place(dimension, origin.getX(), origin.getY(), origin.getZ(), McBuildStage.turns(spot.rotation), null, null,
                new BuildStage.Footing(foundation, soil(spot.x + width / 2, spot.z + depth / 2)));
    }

    private boolean claimed(Candidate spot, int width, int depth) {
        for (int x = spot.x >> 4; x <= spot.x + width - 1 >> 4; x++) {
            for (int z = spot.z >> 4; z <= spot.z + depth - 1 >> 4; z++) {
                if (Lands.GLOBAL.claimed(dimension, x, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    private TbId soil(int x, int z) {
        BlockState state = level.getBlockState(new BlockPos(x, column(x, z) - 1, z));
        boolean turf = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM);
        return McIds.fromLocation(BuiltInRegistries.BLOCK.getKey(turf ? Blocks.DIRT : state.getBlock()));
    }

    private int column(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        if (columns.containsKey(key)) {
            return columns.get(key);
        }
        fresh--;
        int height = measure(x, z);
        columns.put(key, height);
        return height;
    }

    private int measure(int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return TAKEN;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        for (int i = 0; i < PLANT_HEIGHT; i++) {
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) {
                return TAKEN;
            }
            if (natural(state)) {
                return pos.getY() + 1;
            }
            if (!state.isAir() && !state.canBeReplaced() && !state.is(BlockTags.FLOWERS)) {
                return TAKEN;
            }
            pos.move(Direction.DOWN);
        }
        return TAKEN;
    }

    private static boolean natural(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.TERRACOTTA) || state.is(Blocks.ORANGE_TERRACOTTA)
                || state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.NYLIUM) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.END_STONE);
    }
}
