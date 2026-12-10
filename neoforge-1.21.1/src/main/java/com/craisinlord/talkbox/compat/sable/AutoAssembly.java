package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.server.McPieces;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

final class AutoAssembly {
    static final String TOGGLE = "airshipLiftOff";
    static final ResourceLocation VILLAGE = ResourceLocation.fromNamespaceAndPath("integrated_villages", "airship_village");
    static final PieceMatcher SHIPS = PieceMatcher.parse("integrated_villages:airship_village/ship/*");
    private static final int INTERVAL = 40;
    private static final int RADIUS = 6;
    private static final int REACH = 2;
    private static final int FALL = 4;

    private final Moorings moorings;
    private int age;

    AutoAssembly(Moorings moorings) {
        this.moorings = moorings;
    }

    void tick(MinecraftServer server) {
        if (age++ % INTERVAL != 0 || !enabled()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (near(player.serverLevel(), player.chunkPosition()).isPresent()) {
                return;
            }
        }
    }

    Optional<AbilityHooks.Assembly> near(ServerLevel level, ChunkPos center) {
        Structure village = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(VILLAGE);
        if (village == null) {
            return Optional.empty();
        }
        LongSet starts = new LongOpenHashSet();
        for (int x = center.x - RADIUS; x <= center.x + RADIUS; x++) {
            for (int z = center.z - RADIUS; z <= center.z + RADIUS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    starts.addAll(chunk.getReferencesForStructure(village));
                }
            }
        }
        Moorings.Data data = Moorings.data(level);
        for (long packed : starts) {
            ChunkPos origin = new ChunkPos(packed);
            LevelChunk home = level.getChunkSource().getChunkNow(origin.x, origin.z);
            StructureStart start = home == null ? null : home.getStartForStructure(village);
            if (start == null || !start.isValid()) {
                continue;
            }
            BoundingBox box = start.getBoundingBox();
            String key = VILLAGE + "@" + origin.x + "," + origin.z;
            if (data.assembled.contains(key) || !generated(level, box)) {
                continue;
            }
            data.assembled.add(key);
            data.setDirty();
            AbilityHooks.Assembly result = fleet(level, start.getPieces(), box, name(origin), data);
            Talkbox.LOGGER.info("Talkbox airship lift-off: {}", result.message());
            return Optional.of(result);
        }
        return Optional.empty();
    }

    private AbilityHooks.Assembly fleet(ServerLevel level, List<StructurePiece> pieces, BoundingBox box, String fleet, Moorings.Data data) {
        List<StructurePiece> ships = new ArrayList<>();
        List<StructurePiece> rest = new ArrayList<>();
        for (StructurePiece piece : pieces) {
            TbId template = McPieces.templateOf(piece);
            (template != null && SHIPS.matches(template) ? ships : rest).add(piece);
        }
        if (ships.isEmpty()) {
            return ShipAssembly.assemble(level, pieces, box, VILLAGE.toString(), free(level, fleet), moorings);
        }
        BlockPos middle = box.getCenter();
        ships.sort(Comparator.comparingDouble(piece -> piece.getBoundingBox().getCenter().distSqr(middle)));
        Map<StructurePiece, List<StructurePiece>> parts = new LinkedHashMap<>();
        for (StructurePiece ship : ships) {
            parts.put(ship, new ArrayList<>(List.of(ship)));
        }
        for (StructurePiece piece : rest) {
            StructurePiece best = null;
            long most = 0;
            for (StructurePiece ship : ships) {
                long overlap = overlap(reach(ship.getBoundingBox()), piece.getBoundingBox());
                if (overlap > most && volume(piece.getBoundingBox()) <= volume(ship.getBoundingBox())) {
                    best = ship;
                    most = overlap;
                }
            }
            if (best != null) {
                parts.get(best).add(piece);
            }
        }
        Map<StructurePiece, Set<BlockPos>> blocks = new LinkedHashMap<>();
        Map<BlockPos, StructurePiece> owner = new HashMap<>();
        for (Map.Entry<StructurePiece, List<StructurePiece>> part : parts.entrySet()) {
            Set<BlockPos> found = new LinkedHashSet<>();
            for (StructurePiece piece : part.getValue()) {
                TbId template = McPieces.templateOf(piece);
                if (piece instanceof PoolElementStructurePiece pooled && template != null) {
                    ShipAssembly.blocks(level, pooled, template).ifPresent(list -> list.stream().filter(pos -> !owner.containsKey(pos)).forEach(found::add));
                }
            }
            found.forEach(pos -> owner.put(pos, part.getKey()));
            blocks.put(part.getKey(), found);
        }
        for (Map.Entry<BlockPos, StructurePiece> entry : new ArrayList<>(owner.entrySet())) {
            BlockPos pos = entry.getKey();
            if (level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                continue;
            }
            StructurePiece under = owner.get(pos.below());
            if (under != null && under != entry.getValue()) {
                blocks.get(entry.getValue()).remove(pos);
                blocks.get(under).add(pos);
                owner.put(pos, under);
            }
        }
        Map<StructurePiece, List<Entity>> riders = new HashMap<>();
        for (Entity entity : ShipAssembly.fittings(level, box)) {
            StructurePiece ship = standingOn(entity, owner);
            if (ship == null) {
                ship = nearest(entity, ships);
            }
            riders.computeIfAbsent(ship, key -> new ArrayList<>()).add(entity);
        }
        int lifted = 0;
        int total = 0;
        String leader = null;
        for (Map.Entry<StructurePiece, List<StructurePiece>> part : parts.entrySet()) {
            BoundingBox area = reach(part.getKey().getBoundingBox());
            for (StructurePiece piece : part.getValue()) {
                area.encapsulate(piece.getBoundingBox());
            }
            TbId template = McPieces.templateOf(part.getKey());
            String name = free(level, leader == null ? fleet : kind(template) + "_" + fleet.substring(VILLAGE.getPath().length() + 1));
            ShipAssembly.Built built = ShipAssembly.build(level, blocks.get(part.getKey()), riders.getOrDefault(part.getKey(), List.of()), area, template.toString(), name, moorings);
            if (built.ship() == null) {
                Talkbox.LOGGER.info("Talkbox airship lift-off: {}", built.result().message());
                continue;
            }
            if (leader == null) {
                leader = name;
            }
            data.fleets.put(built.ship().getUniqueId(), fleet);
            data.setDirty();
            lifted++;
            total += built.blocks();
        }
        if (lifted == 0) {
            return new AbilityHooks.Assembly(false, "Nothing of " + VILLAGE + " could be lifted.");
        }
        return new AbilityHooks.Assembly(true, "Lifted " + lifted + " ships (" + total + " blocks) of " + VILLAGE
                + " as one fleet; fly " + leader + " to move them all.");
    }

    private static StructurePiece standingOn(Entity entity, Map<BlockPos, StructurePiece> owner) {
        BlockPos feet = entity.blockPosition();
        for (int down = 0; down <= FALL; down++) {
            StructurePiece found = owner.get(feet.below(down));
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static StructurePiece nearest(Entity entity, List<StructurePiece> ships) {
        StructurePiece best = ships.get(0);
        double closest = Double.MAX_VALUE;
        for (StructurePiece ship : ships) {
            double distance = AABB.of(ship.getBoundingBox()).distanceToSqr(entity.position());
            if (distance < closest) {
                best = ship;
                closest = distance;
            }
        }
        return best;
    }

    private static BoundingBox reach(BoundingBox box) {
        return new BoundingBox(box.minX() - REACH, box.minY(), box.minZ() - REACH, box.maxX() + REACH, box.maxY() + REACH, box.maxZ() + REACH);
    }

    private static long overlap(BoundingBox one, BoundingBox other) {
        long x = Math.min(one.maxX(), other.maxX()) - Math.max(one.minX(), other.minX()) + 1;
        long y = Math.min(one.maxY(), other.maxY()) - Math.max(one.minY(), other.minY()) + 1;
        long z = Math.min(one.maxZ(), other.maxZ()) - Math.max(one.minZ(), other.minZ()) + 1;
        return x <= 0 || y <= 0 || z <= 0 ? 0 : x * y * z;
    }

    private static long volume(BoundingBox box) {
        return (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
    }

    private static String kind(TbId template) {
        String path = template.path();
        String kind = path.substring(path.lastIndexOf('/') + 1);
        String prefix = VILLAGE.getPath() + "_";
        return kind.startsWith(prefix) ? kind.substring(prefix.length()) : kind;
    }

    static String name(ChunkPos origin) {
        return VILLAGE.getPath() + "_" + origin.x + "_" + origin.z;
    }

    static String free(ServerLevel level, String base) {
        String name = base;
        for (int n = 2; ShipIndex.named(level, name).isPresent(); n++) {
            name = base + "_" + n;
        }
        return name;
    }

    private static boolean generated(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean enabled() {
        return RunningServer.get().map(server -> server.config().features().isEnabled(TOGGLE)).orElse(false);
    }
}
