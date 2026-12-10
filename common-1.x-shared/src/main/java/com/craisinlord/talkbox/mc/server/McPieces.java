package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.world.PieceFrame;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mixin.common.SinglePoolElementAccessor;
import com.mojang.datafixers.util.Either;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;

public final class McPieces {
    private static final String DEFAULT_NAMESPACE = "minecraft";
    private static final String TAG_PREFIX = "#";
    private static final String TEMPLATE_FIELD = "template";
    private static final Map<Class<?>, Optional<Field>> TEMPLATE_FIELDS = new ConcurrentHashMap<>();

    private McPieces() {}

    public static List<PieceFrame> around(ServerLevel level, BlockPos pos, Collection<String> selectors) {
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Predicate<Structure> wanted = wanted(registry, selectors);
        List<PieceFrame> found = new ArrayList<>();
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            if (!wanted.test(structure)) {
                continue;
            }
            ResourceLocation key = registry.getKey(structure);
            StructureStart start = level.structureManager().getStructureAt(pos, structure);
            if (key == null || !start.isValid()) {
                continue;
            }
            StructurePiece primary = null;
            for (StructurePiece piece : start.getPieces()) {
                if (piece.getBoundingBox().isInside(pos) && (primary == null || volume(piece.getBoundingBox()) < volume(primary.getBoundingBox()))) {
                    primary = piece;
                }
            }
            if (primary == null) {
                continue;
            }
            TbId id = McIds.fromLocation(key);
            Set<TbId> tags = tags(registry, structure);
            for (StructurePiece piece : start.getPieces()) {
                if (piece.getBoundingBox().intersects(primary.getBoundingBox())) {
                    found.add(frame(id, tags, piece));
                }
            }
        }
        return found;
    }

    public static List<PieceFrame> at(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        List<PieceFrame> nearby = around(player.serverLevel(), pos, List.of());
        List<PieceFrame> inside = new ArrayList<>();
        for (TbId structure : nearby.stream().map(PieceFrame::structure).distinct().toList()) {
            smallest(nearby.stream().filter(frame -> frame.structure().equals(structure)).toList(), pos).ifPresent(inside::add);
        }
        return inside;
    }

    public static Optional<StructureFrame> frameAt(ServerPlayer player, String selector) {
        BlockPos pos = player.blockPosition();
        if (selector == null || selector.isEmpty()) {
            return smallest(around(player.serverLevel(), pos, List.of()), pos).map(PieceFrame::frame);
        }
        PieceMatcher matcher;
        try {
            matcher = PieceMatcher.parse(selector);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        ServerLevel level = player.serverLevel();
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Vec3 at = new Vec3(player.getX(), player.getY(), player.getZ());
        PieceFrame best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation key = registry.getKey(structure);
            if (key == null) {
                continue;
            }
            for (StructureStart start : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
                for (StructurePiece piece : start.getPieces()) {
                    TbId template = templateOf(piece);
                    if (!matcher.matches(template)) {
                        continue;
                    }
                    PieceFrame frame = frame(McIds.fromLocation(key), Set.of(), piece);
                    double distance = frame.center().distanceTo(at);
                    if (distance < bestDistance) {
                        best = frame;
                        bestDistance = distance;
                    }
                }
            }
        }
        return Optional.ofNullable(best).map(PieceFrame::frame);
    }

    public static Optional<StructurePiece> pieceNear(ServerLevel level, BlockPos pos, String selector) {
        PieceMatcher matcher = null;
        if (selector != null && !selector.isEmpty()) {
            try {
                matcher = PieceMatcher.parse(selector);
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
        StructurePiece best = null;
        double bestScore = Double.MAX_VALUE;
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            for (StructureStart start : level.structureManager().startsForStructure(SectionPos.of(pos), structure)) {
                for (StructurePiece piece : start.getPieces()) {
                    BoundingBox box = piece.getBoundingBox();
                    double score;
                    if (matcher == null) {
                        if (!box.isInside(pos) || !(piece instanceof PoolElementStructurePiece)) {
                            continue;
                        }
                        score = volume(box);
                    } else {
                        if (!matcher.matches(templateOf(piece))) {
                            continue;
                        }
                        score = box.getCenter().distSqr(pos);
                    }
                    if (score < bestScore) {
                        best = piece;
                        bestScore = score;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    public static boolean exists(Registry<Structure> registry, String selector) {
        if (selector == null || selector.isEmpty()) {
            return false;
        }
        boolean tag = selector.startsWith(TAG_PREFIX);
        Optional<ResourceLocation> id = McIds.parse(tag ? selector.substring(TAG_PREFIX.length()) : selector, DEFAULT_NAMESPACE).map(McIds::toLocation);
        if (id.isEmpty()) {
            return false;
        }
        if (tag) {
            return registry.getTag(TagKey.create(Registries.STRUCTURE, id.get())).isPresent();
        }
        return registry.containsKey(id.get());
    }

    public static TbId templateOf(StructurePiece piece) {
        if (!(piece instanceof PoolElementStructurePiece pooled)) {
            return null;
        }
        StructurePoolElement element = pooled.getElement();
        Either<ResourceLocation, ?> template = element instanceof SinglePoolElement single
                ? ((SinglePoolElementAccessor) single).talkbox$template() : reflectedTemplate(element);
        return template == null ? null : template.left().map(McIds::fromLocation).orElse(null);
    }

    private static Either<ResourceLocation, ?> reflectedTemplate(Object element) {
        Optional<Field> field = TEMPLATE_FIELDS.computeIfAbsent(element.getClass(), McPieces::templateField);
        if (field.isEmpty()) {
            return null;
        }
        try {
            Object value = field.get().get(element);
            if (value instanceof Either<?, ?> either && either.left().orElse(null) instanceof ResourceLocation location) {
                return Either.left(location);
            }
        } catch (IllegalAccessException | RuntimeException e) {
            return null;
        }
        return null;
    }

    private static Optional<Field> templateField(Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && field.getName().equals(TEMPLATE_FIELD) && Either.class.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        return Optional.of(field);
                    } catch (RuntimeException e) {
                        return Optional.empty();
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<PieceFrame> smallest(List<PieceFrame> frames, BlockPos pos) {
        PieceFrame best = null;
        for (PieceFrame frame : frames) {
            if (frame.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) && (best == null || frame.volume() < best.volume())) {
                best = frame;
            }
        }
        return Optional.ofNullable(best);
    }

    private static Predicate<Structure> wanted(Registry<Structure> registry, Collection<String> selectors) {
        if (selectors == null || selectors.isEmpty()) {
            return structure -> true;
        }
        List<Predicate<Structure>> tests = new ArrayList<>();
        for (String selector : selectors) {
            boolean tag = selector.startsWith(TAG_PREFIX);
            McIds.parse(tag ? selector.substring(TAG_PREFIX.length()) : selector, DEFAULT_NAMESPACE).map(McIds::toLocation).ifPresent(id -> {
                if (tag) {
                    TagKey<Structure> key = TagKey.create(Registries.STRUCTURE, id);
                    tests.add(structure -> registry.wrapAsHolder(structure).is(key));
                } else {
                    tests.add(structure -> id.equals(registry.getKey(structure)));
                }
            });
        }
        return structure -> {
            for (Predicate<Structure> test : tests) {
                if (test.test(structure)) {
                    return true;
                }
            }
            return false;
        };
    }

    private static Set<TbId> tags(Registry<Structure> registry, Structure structure) {
        return registry.wrapAsHolder(structure).tags().map(tag -> McIds.fromLocation(tag.location())).collect(Collectors.toSet());
    }

    private static PieceFrame frame(TbId structure, Set<TbId> tags, StructurePiece piece) {
        BoundingBox box = piece.getBoundingBox();
        return new PieceFrame(structure, tags, templateOf(piece), box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(),
                quarterTurns(piece.getRotation()));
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
