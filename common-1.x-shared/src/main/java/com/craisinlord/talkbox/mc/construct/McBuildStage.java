package com.craisinlord.talkbox.mc.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.construct.BuildJob;
import com.craisinlord.talkbox.core.construct.BuildRequest;
import com.craisinlord.talkbox.core.construct.BuildSite;
import com.craisinlord.talkbox.core.construct.BuildStage;
import com.craisinlord.talkbox.core.construct.BuildStep;
import com.craisinlord.talkbox.core.construct.Lands;
import com.craisinlord.talkbox.core.construct.Resident;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.server.McPieces;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import com.craisinlord.talkbox.mc.server.McVillages;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class McBuildStage implements BuildStage {
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final String LOOT_TABLE = "LootTable";
    private static final int MAX_LOOKS_PER_TICK = 4_096;
    private static final int EFFECT_TICKS = 3;
    private static final double WITNESS_DISTANCE = 128;

    private static final class Running {
        private final ServerLevel level;
        private final BlockPlan plan;
        private final BuildWorkers workers;
        private int kept;

        private Running(ServerLevel level, BlockPlan plan, BuildWorkers workers) {
            this.level = level;
            this.plan = plan;
            this.workers = workers;
        }
    }

    private final MinecraftServer server;
    private final McServerPlatform platform;
    private final Map<String, Running> running = new HashMap<>();
    private final Map<String, SiteSearch> searches = new HashMap<>();
    private final Set<UUID> busy = new HashSet<>();
    private Foreman foreman = Foreman.NONE;

    public McBuildStage(McServerPlatform platform) {
        this.platform = platform;
        this.server = platform.server();
    }

    @Override
    public void foreman(Foreman value) {
        foreman = value;
    }

    @Override
    public Place locate(BuildRequest request, TbId dimension, Vec3 near, Village village) {
        for (TbId id : new TbId[] {request.structure(), request.replaces()}) {
            if (id != null && template(id).isEmpty()) {
                return Place.problem("There is no structure file " + id);
            }
        }
        if (request.site() instanceof BuildSite.At at) {
            TbId where = at.dimension() == null ? dimension : at.dimension();
            ServerLevel there = level(where);
            return there == null ? Place.problem("There is no dimension " + where)
                    : new Place(where, at.x(), at.y(), at.z(), at.quarterTurns(), null,
                            McVillages.at(there, new BlockPos(at.x(), at.y(), at.z())).orElse(null));
        }
        ServerLevel level = level(dimension);
        if (level == null) {
            return Place.problem("There is no dimension " + dimension);
        }
        BlockPos from = BlockPos.containing(near.x(), near.y(), near.z());
        if (request.site() instanceof BuildSite.Find) {
            Village around = village == null ? McVillages.at(level, from).orElse(null) : village;
            ServerLevel theirs = around == null ? level : level(around.dimension());
            BlockPos centre = around == null || theirs == null ? from : McVillages.area(theirs, around).map(BoundingBox::getCenter).orElse(null);
            return centre == null ? Place.problem("The village " + around + " is gone")
                    : new Place(around == null ? dimension : around.dimension(), centre.getX(), centre.getY(), centre.getZ(), 0, null, around);
        }
        String selector = ((BuildSite.Piece) request.site()).selector();
        ServerLevel home = village == null ? null : level(village.dimension());
        if (home != null) {
            Optional<PoolElementStructurePiece> theirs = McVillages.piece(home, village, selector, home == level ? from : null);
            if (theirs.isPresent()) {
                return place(village.dimension(), theirs.get(), village);
            }
        }
        Optional<StructurePiece> piece = McPieces.pieceNear(level, from, selector);
        if (piece.isEmpty() || !(piece.get() instanceof PoolElementStructurePiece pooled)) {
            return Place.problem("The structure here has no piece " + selector);
        }
        return place(dimension, pooled, McVillages.at(level, pooled.getPosition()).orElse(null));
    }

    private static Place place(TbId dimension, PoolElementStructurePiece piece, Village village) {
        BlockPos origin = piece.getPosition();
        return new Place(dimension, origin.getX(), origin.getY(), origin.getZ(), turns(piece.getRotation()), null, village);
    }

    @Override
    public Optional<Place> search(BuildJob job, Collection<BuildJob> others) {
        ServerLevel level = level(job.dimension());
        StructureTemplate template = template(job.request().structure()).orElse(null);
        if (level == null || template == null) {
            return Optional.of(Place.problem("its structure file or dimension is gone"));
        }
        BlockPos centre = new BlockPos(job.x(), job.y(), job.z());
        if (!level.isLoaded(centre)) {
            return Optional.empty();
        }
        SiteSearch search = searches.computeIfAbsent(job.key(), key -> new SiteSearch(level, template, (BuildSite.Find) job.request().site(),
                job.request().ignoreClaims(), centre, job.village() == null ? null : McVillages.area(level, job.village()).orElse(null),
                others.stream().filter(other -> other.dimension().equals(job.dimension())).flatMap(other -> area(other).stream()).toList()));
        Optional<Place> place = search.tick();
        if (place.isEmpty()) {
            return place;
        }
        searches.remove(job.key());
        if (place.get().found()) {
            BoundingBox chosen = area(new BuildJob(job.request().at(new BuildSite.At(0, 0, 0, 0, null)), place.get(), null)).orElseThrow();
            if (others.stream().filter(other -> other.dimension().equals(job.dimension())).anyMatch(other -> area(other).filter(chosen::intersects)
                    .isPresent())) {
                return Optional.empty();
            }
        }
        return place;
    }

    private Optional<BoundingBox> area(BuildJob job) {
        return job.state() == BuildJob.State.SEARCHING ? Optional.empty() : template(job.request().structure()).map(template -> {
            BoundingBox box = template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation(job.quarterTurns())),
                    new BlockPos(job.x(), job.y(), job.z()));
            return deeper(box, job.depth());
        });
    }

    private static BoundingBox deeper(BoundingBox box, int depth) {
        return new BoundingBox(box.minX(), box.minY() - depth, box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    @Override
    public List<Lands.Chunk> chunks(BuildJob job) {
        List<Lands.Chunk> chunks = new ArrayList<>();
        area(job).ifPresent(box -> {
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                    chunks.add(new Lands.Chunk(x, z));
                }
            }
        });
        return chunks;
    }

    @Override
    public Optional<StructureFrame> frame(BuildJob job) {
        return area(job).map(box -> StructureFrame.fromBox(box.minX(), box.minY() + job.depth(), box.minZ(), box.maxX() + 1.0, box.maxY() + 1.0,
                box.maxZ() + 1.0, job.quarterTurns()));
    }

    private static BlockState fill(BuildJob job) {
        return job.footing() == null ? Blocks.DIRT.defaultBlockState()
                : BuiltInRegistries.BLOCK.getOptional(McIds.toLocation(job.footing().block())).orElse(Blocks.DIRT).defaultBlockState();
    }

    @Override
    public Progress advance(BuildJob job, int blocks) {
        ServerLevel level = level(job.dimension());
        if (level == null) {
            return new Progress(Status.FAILED, job.cursor(), job.total(), "there is no dimension " + job.dimension());
        }
        BlockPos origin = new BlockPos(job.x(), job.y(), job.z());
        Running run = running.get(job.key());
        if (run == null) {
            if (!level.isLoaded(origin)) {
                return new Progress(Status.WAITING, job.cursor(), job.total(), "");
            }
            StructureTemplate template = template(job.request().structure()).orElse(null);
            TbId replaces = job.request().replaces();
            StructureTemplate replaced = replaces == null ? null : template(replaces).orElse(null);
            if (template == null || replaces != null && replaced == null) {
                return new Progress(Status.FAILED, job.cursor(), job.total(), "its structure file is gone");
            }
            BoundingBox site = deeper(template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation(job.quarterTurns())), origin), job.depth());
            if (replaced == null) {
                if (!loaded(level, site)) {
                    return new Progress(Status.WAITING, job.cursor(), job.total(), "");
                }
                if (!job.copied() && job.total() == 0) {
                    job.copied(copy(level, site, job.key()));
                }
            }
            run = new Running(level, BlockPlan.of(level, template, replaced, origin, rotation(job.quarterTurns()), job.depth(), fill(job)),
                    job.request().crew().count() == 0 ? null : new BuildWorkers(platform, foreman, job.request().crew(), site, busy));
            running.put(job.key(), run);
        }
        List<BlockPlan.Step> steps = run.plan.steps();
        int total = steps.size() * 2;
        int cursor = job.total() == total ? job.cursor() : 0;
        int limit = job.lastStep() ? total : steps.size() * job.step().percent() / 100;
        if (run.workers != null && cursor < Math.min(limit, steps.size())) {
            run.workers.tick(level, steps.get(cursor));
        } else if (run.workers != null && job.lastStep()) {
            run.workers.dismissAll(level);
        }
        Progress placed = place(level, run, steps, cursor, limit, blocks, job.request().effects(), false);
        cursor = placed.cursor();
        if (placed.status() == Status.WAITING || cursor < limit) {
            return placed;
        }
        if (!job.lastStep()) {
            return new Progress(Status.STEP, cursor, total, "");
        }
        if (!job.request().residents().isEmpty() && template(job.request().structure()).isPresent()) {
            for (Resident resident : job.request().residents()) {
                if (!level.isLoaded(BlockPos.containing(spot(job, resident.x(), resident.y(), resident.z())))) {
                    return new Progress(Status.WAITING, cursor, total, "");
                }
            }
        }
        if (job.request().entities()) {
            for (BlockPlan.Mob mob : run.plan.entities()) {
                if (!level.isLoaded(BlockPos.containing(mob.pos()))) {
                    return new Progress(Status.WAITING, cursor, total, "");
                }
            }
            List<String> arrived = new ArrayList<>();
            run.plan.entities().forEach(mob -> spawn(level, mob, rotation(job.quarterTurns())).ifPresent(arrived::add));
            job.arrived(arrived);
        }
        return new Progress(Status.FINISHED, cursor, total, kept(run));
    }

    private static String kept(Running run) {
        return run.kept == 0 ? "" : run.kept + " block(s) in the way were left alone";
    }

    private static Progress place(ServerLevel level, Running run, List<BlockPlan.Step> steps, int from, int limit, int blocks, boolean effects,
            boolean undoing) {
        int total = steps.size() * 2;
        int cursor = from;
        int left = blocks;
        for (int looked = 0; cursor < limit && looked < MAX_LOOKS_PER_TICK; looked++) {
            boolean settling = cursor >= steps.size();
            BlockPlan.Step step = steps.get(settling ? cursor - steps.size() : cursor);
            if (!level.isLoaded(step.pos())) {
                return new Progress(Status.WAITING, cursor, total, "");
            }
            if (settling) {
                settle(level, step);
                cursor++;
                continue;
            }
            BlockState current = level.getBlockState(step.pos());
            if (current != step.state() && !replaceable(level, step, current, undoing)) {
                run.kept++;
            } else if (current != step.state()) {
                if (left <= 0) {
                    break;
                }
                left--;
                place(level, step);
                if (effects && left == 0 && level.getGameTime() % EFFECT_TICKS == 0) {
                    effects(level, step);
                }
            }
            cursor++;
        }
        return new Progress(Status.WORKING, cursor, total, "");
    }

    @Override
    public Progress undo(BuildJob job) {
        ServerLevel level = level(job.dimension());
        StructureTemplate built = template(job.request().structure()).orElse(null);
        if (level == null || built == null) {
            return new Progress(Status.FAILED, job.cursor(), job.total(), "its structure file or dimension is gone");
        }
        BlockPos origin = new BlockPos(job.x(), job.y(), job.z());
        Running run = running.get(job.key());
        if (run == null) {
            Rotation rotation = rotation(job.quarterTurns());
            BoundingBox site = deeper(built.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), origin), job.depth());
            if (!loaded(level, site)) {
                return new Progress(Status.WAITING, job.cursor(), job.total(), "");
            }
            TbId replaces = job.request().replaces();
            StructureTemplate earlier = template(replaces == null ? copyId(job.key()) : replaces).orElse(null);
            if (earlier == null) {
                return new Progress(Status.FAILED, job.cursor(), job.total(), "the copy of what stood there is gone");
            }
            run = new Running(level, replaces == null
                    ? BlockPlan.back(level, built, origin, rotation, earlier, new BlockPos(site.minX(), site.minY(), site.minZ()), Rotation.NONE,
                            job.depth(), fill(job))
                    : BlockPlan.back(level, built, origin, rotation, earlier, origin, rotation, 0, fill(job)), null);
            running.put(job.key(), run);
        }
        List<BlockPlan.Step> steps = run.plan.steps();
        int total = steps.size() * 2;
        Progress placed = place(level, run, steps, job.total() == total ? job.cursor() : 0, total, MAX_LOOKS_PER_TICK, false, true);
        if (placed.cursor() < total) {
            return placed;
        }
        for (String id : job.arrived()) {
            platform.findEntity(id).ifPresent(Entity::discard);
        }
        return new Progress(Status.FINISHED, total, total, kept(run));
    }

    public int workers(String key) {
        Running run = running.get(key);
        return run == null || run.workers == null ? 0 : run.workers.working();
    }

    private static boolean loaded(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (!level.isLoaded(new BlockPos(x << 4, box.minY(), z << 4))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static TbId copyId(String key) {
        return TbId.talkbox("before/" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)));
    }

    private boolean copy(ServerLevel level, BoundingBox box, String key) {
        ResourceLocation id = McIds.toLocation(copyId(key));
        StructureTemplate copy = server.getStructureManager().getOrCreate(id);
        copy.fillFromWorld(level, new BlockPos(box.minX(), box.minY(), box.minZ()), box.getLength().offset(1, 1, 1), false, null);
        boolean saved = server.getStructureManager().save(id);
        server.getStructureManager().remove(id);
        return saved;
    }

    private static net.minecraft.world.phys.Vec3 spot(BuildJob job, double x, double y, double z) {
        return StructureTemplate.transform(new net.minecraft.world.phys.Vec3(x, y, z), Mirror.NONE, rotation(job.quarterTurns()), BlockPos.ZERO)
                .add(job.x(), job.y(), job.z());
    }

    @Override
    public List<NpcHandle> moveIn(BuildJob job) {
        ServerLevel level = level(job.dimension());
        List<NpcHandle> npcs = new ArrayList<>();
        for (Resident resident : level == null ? List.<Resident>of() : job.request().residents()) {
            try {
                moveIn(level, job, resident).ifPresent(npcs::add);
            } catch (RuntimeException e) {
                platform.log().error("Talkbox build " + job.id() + ": " + resident.entity() + " could not move in", e);
            }
        }
        return npcs;
    }

    private Optional<NpcHandle> moveIn(ServerLevel level, BuildJob job, Resident resident) {
        Entity entity = BuiltInRegistries.ENTITY_TYPE.getOptional(McIds.toLocation(resident.entity())).map(type -> type.create(level)).orElse(null);
        if (entity == null) {
            platform.log().warn("Talkbox build " + job.id() + ": there is no entity " + resident.entity());
            return Optional.empty();
        }
        net.minecraft.world.phys.Vec3 at = spot(job, resident.x(), resident.y(), resident.z());
        float yaw = Mth.wrapDegrees(resident.yaw() + 90f * job.quarterTurns());
        entity.moveTo(at.x, at.y, at.z, yaw, 0f);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
        if (entity instanceof Mob mob) {
            BuildCompat.settleIn(level, mob);
        }
        if (entity instanceof Villager villager && resident.profession() != null) {
            BuiltInRegistries.VILLAGER_PROFESSION.getOptional(McIds.toLocation(resident.profession())).ifPresent(profession -> {
                villager.setVillagerData(villager.getVillagerData().setProfession(profession).setLevel(1));
                villager.setVillagerXp(1);
            });
        }
        if (resident.npc() != null && platform.runtime().bindings().set(entity, resident.npc())) {
            String id = entity.getStringUUID();
            platform.runtime().safely("onEntityBindingChanged", hooks -> hooks.onEntityBindingChanged(id, resident.npc()));
        }
        if (!level.addFreshEntity(entity)) {
            platform.log().warn("Talkbox build " + job.id() + ": " + resident.entity() + " could not move in");
            return Optional.empty();
        }
        job.arrived(List.of(entity.getStringUUID()));
        return platform.runtime().bindings().handle(entity);
    }

    @Override
    public List<String> check(BuildRequest request) {
        List<String> problems = new ArrayList<>();
        StructureTemplate built = file(request.structure(), problems);
        StructureTemplate replaced = request.replaces() == null ? null : file(request.replaces(), problems);
        if (built != null && replaced != null && !built.getSize().equals(replaced.getSize())) {
            problems.add(request.structure() + " is " + size(built) + " but " + request.replaces() + " is " + size(replaced)
                    + "; both must have the same size");
        }
        if (request.site() instanceof BuildSite.Piece piece && !piece.selector().contains(PieceMatcher.WILDCARD)) {
            StructureTemplate standing = file(TbId.parse(piece.selector(), PieceMatcher.DEFAULT_NAMESPACE), problems);
            if (built != null && standing != null && !built.getSize().equals(standing.getSize())) {
                problems.add(request.structure() + " is " + size(built) + " but the piece " + piece.selector() + " is " + size(standing)
                        + ", so it will not line up");
            }
        }
        for (BuildStep step : request.steps()) {
            for (ItemTake need : step.needs()) {
                if (!need.matcher().tag() && !BuiltInRegistries.ITEM.containsKey(McIds.toLocation(need.matcher().id()))) {
                    problems.add("there is no item " + need.matcher().id());
                }
            }
        }
        for (Resident resident : request.residents()) {
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(McIds.toLocation(resident.entity()))) {
                problems.add("there is no entity " + resident.entity());
            }
            if (resident.profession() != null && !BuiltInRegistries.VILLAGER_PROFESSION.containsKey(McIds.toLocation(resident.profession()))) {
                problems.add("there is no villager profession " + resident.profession());
            }
        }
        return problems.stream().distinct().toList();
    }

    private StructureTemplate file(TbId id, List<String> problems) {
        StructureTemplate found = template(id).orElse(null);
        if (found == null) {
            problems.add("there is no structure file " + id);
        }
        return found;
    }

    private static String size(StructureTemplate template) {
        return template.getSize().getX() + "x" + template.getSize().getY() + "x" + template.getSize().getZ();
    }

    private static boolean replaceable(ServerLevel level, BlockPlan.Step step, BlockState current, boolean undoing) {
        if (current.isAir()) {
            return true;
        }
        if (current.getDestroySpeed(level, step.pos()) < 0) {
            return false;
        }
        BlockEntity stored = level.getBlockEntity(step.pos());
        if (step.expected() == null) {
            return stored == null;
        }
        return current.canBeReplaced() || current.is(step.expected().getBlock())
                && (!(stored instanceof Container container) || undoing && untouched(level, step, stored, container));
    }

    private static boolean untouched(ServerLevel level, BlockPlan.Step step, BlockEntity stored, Container container) {
        CompoundTag now = BuildCompat.saved(level, stored);
        if (now.contains(LOOT_TABLE) || container.isEmpty()) {
            return true;
        }
        BlockEntity built = step.expectedData() == null ? null : stored.getType().create(step.pos(), stored.getBlockState());
        if (built == null) {
            return false;
        }
        BuildCompat.load(level, built, step.expectedData());
        return now.equals(BuildCompat.saved(level, built));
    }

    private static void place(ServerLevel level, BlockPlan.Step step) {
        if (!level.setBlock(step.pos(), step.state(), PLACE_FLAGS) || step.data() == null) {
            return;
        }
        BlockEntity entity = level.getBlockEntity(step.pos());
        if (entity == null) {
            return;
        }
        CompoundTag data = step.data().copy();
        data.putInt("x", step.pos().getX());
        data.putInt("y", step.pos().getY());
        data.putInt("z", step.pos().getZ());
        BuildCompat.load(level, entity, data);
        entity.setChanged();
        level.sendBlockUpdated(step.pos(), step.state(), step.state(), Block.UPDATE_CLIENTS);
    }

    private static void settle(ServerLevel level, BlockPlan.Step step) {
        BlockState current = level.getBlockState(step.pos());
        if (!current.is(step.state().getBlock())) {
            return;
        }
        if (step.phase() != BlockPlan.Phase.FLUID) {
            BlockState shaped = Block.updateFromNeighbourShapes(current, level, step.pos());
            if (shaped != current) {
                level.setBlock(step.pos(), shaped, PLACE_FLAGS);
            }
        }
        level.blockUpdated(step.pos(), step.state().getBlock());
    }

    private static void effects(ServerLevel level, BlockPlan.Step step) {
        boolean fluid = step.phase() == BlockPlan.Phase.FLUID;
        if (step.state().isAir()) {
            return;
        }
        ParticleOptions particle = fluid ? ParticleTypes.SPLASH : new BlockParticleOption(ParticleTypes.BLOCK, step.state());
        SoundEvent sound = fluid ? SoundEvents.BUCKET_EMPTY : step.state().getSoundType().getPlaceSound();
        level.sendParticles(particle, step.pos().getX() + 0.5, step.pos().getY() + 0.8, step.pos().getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.05);
        level.playSound(null, step.pos(), sound, SoundSource.BLOCKS, 0.7f, 0.9f + level.random.nextFloat() * 0.2f);
    }

    private static Optional<String> spawn(ServerLevel level, BlockPlan.Mob mob, Rotation rotation) {
        CompoundTag data = mob.data().copy();
        data.remove("UUID");
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(mob.pos().x));
        pos.add(DoubleTag.valueOf(mob.pos().y));
        pos.add(DoubleTag.valueOf(mob.pos().z));
        data.put("Pos", pos);
        Optional<Entity> made = EntityType.create(data, level);
        return made.filter(entity -> {
            float turned = entity.rotate(rotation) + entity.mirror(Mirror.NONE) - entity.getYRot();
            entity.moveTo(mob.pos().x, mob.pos().y, mob.pos().z, turned, entity.getXRot());
            return level.tryAddFreshEntityWithPassengers(entity);
        }).map(Entity::getStringUUID);
    }

    @Override
    public List<UUID> witnesses(BuildJob job) {
        ServerLevel level = level(job.dimension());
        return level == null ? List.of() : level.players().stream()
                .filter(player -> player.distanceToSqr(job.x(), job.y(), job.z()) <= WITNESS_DISTANCE * WITNESS_DISTANCE)
                .map(Entity::getUUID).toList();
    }

    @Override
    public void rest(String key) {
        Running run = running.get(key);
        if (run != null && run.workers != null) {
            run.workers.dismissAll(run.level);
        }
    }

    @Override
    public void forget(String key) {
        rest(key);
        running.remove(key);
        searches.remove(key);
    }

    private Optional<StructureTemplate> template(TbId id) {
        return server.getStructureManager().get(McIds.toLocation(id));
    }

    private ServerLevel level(TbId dimension) {
        return dimension == null ? null : server.getLevel(McIds.key(Registries.DIMENSION, dimension));
    }

    private static Rotation rotation(int quarterTurns) {
        return Rotation.values()[Math.floorMod(quarterTurns, 4)];
    }

    static int turns(Rotation rotation) {
        return rotation.ordinal();
    }
}
