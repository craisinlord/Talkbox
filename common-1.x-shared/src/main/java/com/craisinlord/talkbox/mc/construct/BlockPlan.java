package com.craisinlord.talkbox.mc.construct;

import com.craisinlord.talkbox.Talkbox;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

record BlockPlan(List<Step> steps, List<Mob> entities) {
    enum Phase { CLEAR, SOLID, DETAIL, FLUID }

    record Step(BlockPos pos, BlockState state, CompoundTag data, BlockState expected, CompoundTag expectedData, Phase phase) {}

    record Mob(Vec3 pos, CompoundTag data) {}

    private record Cell(BlockState state, CompoundTag data) {}

    static BlockPlan of(ServerLevel level, StructureTemplate template, StructureTemplate replaced, BlockPos origin, Rotation rotation,
            int depth, BlockState fill) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
        CompoundTag saved = template.save(new CompoundTag());
        Map<BlockPos, Cell> cells = cells(level, saved, settings, origin);
        Map<BlockPos, Cell> before = replaced == null ? null : cells(level, replaced.save(new CompoundTag()), settings, origin);
        List<Step> steps = new ArrayList<>(steps(cells, before, origin));
        for (BlockPos pos : foundation(cells, origin, depth)) {
            BlockState current = level.isLoaded(pos) ? level.getBlockState(pos) : Blocks.AIR.defaultBlockState();
            if (current.is(fill.getBlock()) || current.canBeReplaced()) {
                steps.add(new Step(pos, fill, null, Blocks.AIR.defaultBlockState(), null, Phase.SOLID));
            }
        }
        steps.sort(order(origin));
        return new BlockPlan(List.copyOf(steps), mobs(saved, settings, origin));
    }

    static BlockPlan back(ServerLevel level, StructureTemplate built, BlockPos origin, Rotation rotation, StructureTemplate earlier, BlockPos earlierOrigin,
            Rotation earlierRotation, int depth, BlockState fill) {
        Map<BlockPos, Cell> before = cells(level, built.save(new CompoundTag()), new StructurePlaceSettings().setRotation(rotation), origin);
        Map<BlockPos, Cell> cells = cells(level, earlier.save(new CompoundTag()), new StructurePlaceSettings().setRotation(earlierRotation),
                earlierOrigin);
        foundation(before, origin, depth).forEach(pos -> before.put(pos, new Cell(fill, null)));
        return new BlockPlan(steps(cells, before, origin), List.of());
    }

    private static List<BlockPos> foundation(Map<BlockPos, Cell> cells, BlockPos origin, int depth) {
        List<BlockPos> under = new ArrayList<>();
        cells.forEach((pos, cell) -> {
            if (pos.getY() == origin.getY() && !cell.state().isAir()) {
                for (int down = 1; down <= depth; down++) {
                    under.add(pos.below(down));
                }
            }
        });
        return under;
    }

    private static List<Step> steps(Map<BlockPos, Cell> cells, Map<BlockPos, Cell> before, BlockPos origin) {
        List<Step> steps = new ArrayList<>();
        cells.forEach((pos, cell) -> {
            BlockState expected = null;
            CompoundTag expectedData = null;
            if (before != null) {
                Cell old = before.get(pos);
                if (old == null) {
                    return;
                }
                expected = old.state();
                expectedData = old.data();
                if (expected == cell.state()) {
                    return;
                }
            }
            steps.add(new Step(pos, cell.state(), cell.data(), expected, expectedData, phase(cell)));
        });
        steps.sort(order(origin));
        return List.copyOf(steps);
    }

    private static Phase phase(Cell cell) {
        BlockState state = cell.state();
        if (state.isAir()) {
            return Phase.CLEAR;
        }
        if (state.getBlock() instanceof LiquidBlock) {
            return Phase.FLUID;
        }
        return cell.data() == null && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? Phase.SOLID : Phase.DETAIL;
    }

    private static Comparator<Step> order(BlockPos origin) {
        return Comparator.<Step>comparingInt(BlockPlan::stage)
                .thenComparingInt(step -> topDown(step.phase()) ? -step.pos().getY() : step.pos().getY())
                .thenComparing(Step::phase)
                .thenComparingInt(step -> step.state().getFluidState().isSource() ? 0 : 1)
                .thenComparingInt(step -> -step.state().getFluidState().getAmount())
                .thenComparingDouble(step -> step.pos().distSqr(origin))
                .thenComparingInt(step -> step.pos().getX())
                .thenComparingInt(step -> step.pos().getZ());
    }

    private static int stage(Step step) {
        return step.phase() == Phase.CLEAR ? 0 : step.phase() == Phase.FLUID ? 2 : 1;
    }

    private static boolean topDown(Phase phase) {
        return phase == Phase.CLEAR || phase == Phase.FLUID;
    }

    private static Map<BlockPos, Cell> cells(ServerLevel level, CompoundTag saved, StructurePlaceSettings settings, BlockPos origin) {
        HolderLookup<Block> blocks = level.holderLookup(Registries.BLOCK);
        List<BlockState> palette = new ArrayList<>();
        ListTag states = palette(saved, origin);
        for (int i = 0; i < states.size(); i++) {
            palette.add(NbtUtils.readBlockState(blocks, states.getCompound(i)));
        }
        Map<BlockPos, Cell> cells = new HashMap<>();
        ListTag list = saved.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ListTag at = entry.getList("pos", Tag.TAG_INT);
            BlockState state = palette.get(entry.getInt("state"));
            CompoundTag data = entry.contains("nbt", Tag.TAG_COMPOUND) ? entry.getCompound("nbt").copy() : null;
            if (state.is(Blocks.JIGSAW)) {
                state = finalState(blocks, data);
                data = null;
            }
            if (state == null || state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.STRUCTURE_BLOCK)) {
                continue;
            }
            BlockPos pos = StructureTemplate.calculateRelativePosition(settings, new BlockPos(at.getInt(0), at.getInt(1), at.getInt(2))).offset(origin);
            cells.put(pos.immutable(), new Cell(state.rotate(settings.getRotation()), data));
        }
        return cells;
    }

    private static ListTag palette(CompoundTag saved, BlockPos origin) {
        if (!saved.contains("palettes", Tag.TAG_LIST)) {
            return saved.getList("palette", Tag.TAG_COMPOUND);
        }
        ListTag all = saved.getList("palettes", Tag.TAG_LIST);
        return all.getList(RandomSource.create(Mth.getSeed(origin)).nextInt(all.size()));
    }

    private static BlockState finalState(HolderLookup<Block> blocks, CompoundTag data) {
        String text = data == null ? "" : data.getString("final_state");
        if (text.isEmpty()) {
            return Blocks.AIR.defaultBlockState();
        }
        try {
            return BlockStateParser.parseForBlock(blocks, text, true).blockState();
        } catch (CommandSyntaxException e) {
            Talkbox.LOGGER.warn("Talkbox could not read the jigsaw final state {}", text);
            return null;
        }
    }

    private static List<Mob> mobs(CompoundTag saved, StructurePlaceSettings settings, BlockPos origin) {
        List<Mob> mobs = new ArrayList<>();
        ListTag list = saved.getList("entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ListTag at = entry.getList("pos", Tag.TAG_DOUBLE);
            Vec3 local = new Vec3(at.getDouble(0), at.getDouble(1), at.getDouble(2));
            Vec3 turned = StructureTemplate.transform(local, settings.getMirror(), settings.getRotation(), settings.getRotationPivot());
            mobs.add(new Mob(turned.add(Vec3.atLowerCornerOf(origin)), entry.getCompound("nbt").copy()));
        }
        return List.copyOf(mobs);
    }
}
