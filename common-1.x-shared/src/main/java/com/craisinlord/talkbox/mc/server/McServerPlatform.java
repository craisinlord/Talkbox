package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.ability.NpcAbilities;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.server.HeldItem;
import com.craisinlord.talkbox.core.behavior.server.MotionStage;
import com.craisinlord.talkbox.core.construct.BuildStage;
import com.craisinlord.talkbox.core.combat.CombatStage;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.criterion.CriterionEvent;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.platform.ChatLine;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.respawn.RespawnRequest;
import com.craisinlord.talkbox.core.respawn.RespawnResult;
import com.craisinlord.talkbox.core.sequence.server.SequenceStage;
import com.craisinlord.talkbox.core.server.hooks.CommandFeedback;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.wand.WandTarget;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.world.PieceFrame;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.core.world.WorldView;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxPermissions;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.binding.BlockHandles;
import com.craisinlord.talkbox.mc.construct.McBuildStage;
import com.craisinlord.talkbox.mc.combat.McCombat;
import com.craisinlord.talkbox.mc.command.SummonCommand;
import com.craisinlord.talkbox.mc.criterion.TalkboxCriteria;
import com.craisinlord.talkbox.mc.entity.NpcPresentationApplier;
import com.craisinlord.talkbox.mc.entity.NpcProtection;
import com.craisinlord.talkbox.mc.entity.NpcRespawner;
import com.craisinlord.talkbox.mc.entity.NpcTalkTracker;
import com.craisinlord.talkbox.mc.interact.WandActions;
import com.craisinlord.talkbox.mc.net.TalkboxNetwork;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.craisinlord.talkbox.mc.text.McText;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class McServerPlatform implements ServerPlatform {
    public static final String WORLD_DATA_FOLDER = "talkbox";
    public static final double UNREACHABLE = Double.MAX_VALUE;
    private static final double SUMMON_DISTANCE = 2.0;
    private static final double SPOT_REACH = 6.0;
    public static final String DISCONNECT_REASON = "Talkbox version mismatch";

    private final MinecraftServer server;
    private final TalkboxRuntime runtime;
    private final NpcTalkTracker talkTracker = new NpcTalkTracker();
    private final MobControl mobControl = new MobControl(talkTracker);
    private final ItemMatching itemMatching;
    private final NpcPresentationApplier presentation;
    private final PlayerWatcher watcher;
    private final McSequenceStage stage;
    private final CombatStage combat;
    private final BuildStage builds;
    private final Map<UUID, ServerPlayer> joining = new HashMap<>();

    public McServerPlatform(MinecraftServer server, TalkboxRuntime runtime) {
        this.server = server;
        this.runtime = runtime;
        this.itemMatching = new ItemMatching(server, runtime.log());
        this.presentation = new NpcPresentationApplier(itemMatching);
        this.watcher = new PlayerWatcher(runtime);
        this.stage = new McSequenceStage(this);
        this.combat = McCombat.stage(this);
        this.builds = new McBuildStage(this);
    }

    public MinecraftServer server() {
        return server;
    }

    public TalkboxRuntime runtime() {
        return runtime;
    }

    public NpcTalkTracker talkTracker() {
        return talkTracker;
    }

    public MobControl mobControl() {
        return mobControl;
    }

    @Override
    public MotionStage motionStage() {
        return stage;
    }

    @Override
    public CombatStage combatStage() {
        return combat;
    }

    @Override
    public Optional<Village> villageAt(UUID player) {
        ServerPlayer online = player(player);
        return online == null ? Optional.empty() : McVillages.at(online.serverLevel(), online.blockPosition());
    }

    @Override
    public Optional<Village> villageOf(NpcHandle npc) {
        if (npc.kind() == NpcHandle.Kind.BLOCK) {
            return BlockHandles.parse(npc.handle()).flatMap(location -> {
                ServerLevel level = server.getLevel(location.dimension());
                return level == null ? Optional.empty() : McVillages.at(level, location.pos());
            });
        }
        return findEntity(npc).flatMap(entity -> entity.level() instanceof ServerLevel level ? McVillages.at(level, entity.blockPosition())
                : Optional.empty());
    }

    @Override
    public BuildStage buildStage() {
        return builds;
    }

    public McSequenceStage stage() {
        return stage;
    }

    @Override
    public SequenceStage sequenceStage() {
        return stage;
    }

    @Override
    public Optional<HeldItem> heldItem(UUID player) {
        ServerPlayer online = player(player);
        if (online == null) {
            return Optional.empty();
        }
        ItemStack stack = online.getMainHandItem();
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        TbId item = McIds.fromLocation(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        Set<TbId> tags = stack.getTags().map(tag -> McIds.fromLocation(tag.location())).collect(Collectors.toSet());
        return Optional.of(new HeldItem(item, tags));
    }

    public PlayerWatcher watcher() {
        return watcher;
    }

    public void disconnect(UUID player, String reason) {
        ServerPlayer target = player(player);
        if (target != null) {
            target.connection.disconnect(Component.literal(reason == null || reason.isEmpty() ? DISCONNECT_REASON : reason));
        }
    }

    public ItemMatching itemMatching() {
        return itemMatching;
    }

    public ServerPlayer player(UUID player) {
        ServerPlayer listed = server.getPlayerList().getPlayer(player);
        return listed != null ? listed : joining.get(player);
    }

    public void beginJoin(ServerPlayer player) {
        joining.put(player.getUUID(), player);
    }

    public void endJoin(ServerPlayer player) {
        joining.remove(player.getUUID());
    }

    @Override
    public boolean onServerThread() {
        return server.isSameThread();
    }

    @Override
    public void send(UUID player, byte[] frame) {
        ServerPlayer target = player(player);
        if (target != null) {
            TalkboxNetwork.send(target, frame);
        }
    }

    @Override
    public Collection<UUID> onlinePlayers() {
        return server.getPlayerList().getPlayers().stream().map(Entity::getUUID).toList();
    }

    @Override
    public boolean isOnline(UUID player) {
        return player(player) != null;
    }

    @Override
    public Optional<String> playerName(UUID player) {
        ServerPlayer online = player(player);
        if (online != null) {
            return Optional.of(online.getGameProfile().getName());
        }
        if (server.getProfileCache() == null) {
            return Optional.empty();
        }
        return server.getProfileCache().get(player).map(profile -> profile.getName());
    }

    @Override
    public boolean hasPermission(UUID player, TalkboxPermission permission) {
        ServerPlayer online = player(player);
        return online != null && TalkboxPermissions.has(online, permission);
    }

    @Override
    public boolean isSingleplayerHost(UUID player) {
        ServerPlayer online = player(player);
        return online != null && server.isSingleplayerOwner(online.getGameProfile());
    }

    @Override
    public void fireCriterion(UUID player, CriterionEvent event) {
        ServerPlayer online = player(player);
        if (online != null) {
            TalkboxCriteria.fire(online, event);
        }
    }

    @Override
    public WorldView worldView(UUID player, NpcHandle npc) {
        return new McWorldView(this, player, npc);
    }

    @Override
    public WorldEffects worldEffects(UUID player, NpcHandle npc) {
        return new McWorldEffects(this, player, npc);
    }

    @Override
    public Optional<NpcHandle> resolveNpc(String handle) {
        if (handle == null || handle.isEmpty()) {
            return Optional.empty();
        }
        if (BlockHandles.isBlockHandle(handle)) {
            return runtime.hooks().blockBinding(handle).map(npc -> NpcHandle.block(npc, handle));
        }
        return findEntity(handle).flatMap(entity -> runtime.bindings().handle(entity));
    }

    public Optional<Entity> findEntity(String uuidText) {
        UUID id;
        try {
            id = UUID.fromString(uuidText);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(id);
            if (entity != null && entity.isAlive()) {
                return Optional.of(entity);
            }
        }
        return Optional.empty();
    }

    public Optional<Entity> findEntity(NpcHandle npc) {
        if (npc == null || npc.kind() != NpcHandle.Kind.ENTITY) {
            return Optional.empty();
        }
        return findEntity(npc.handle());
    }

    @Override
    public double distanceTo(UUID player, NpcHandle npc) {
        ServerPlayer online = player(player);
        if (online == null) {
            return UNREACHABLE;
        }
        return switch (npc.kind()) {
            case ENTITY -> findEntity(npc)
                    .filter(entity -> entity.level() == online.level())
                    .map(entity -> (double) online.distanceTo(entity))
                    .orElse(UNREACHABLE);
            case BLOCK -> BlockHandles.parse(npc.handle())
                    .filter(location -> location.dimension().equals(online.level().dimension()))
                    .map(location -> Math.sqrt(online.distanceToSqr(Vec3.atCenterOf(location.pos()))))
                    .orElse(UNREACHABLE);
            case ITEM, VIRTUAL -> 0.0;
        };
    }

    @Override
    public void setNpcTalking(NpcHandle npc, UUID player, boolean talking) {
        findEntity(npc).ifPresent(entity -> talkTracker.setTalking(entity, player, talking));
    }

    @Override
    public void applyNpcPresentation(NpcHandle npc, String displayNameJson, String titleJson, NpcDefinition.Appearance appearance) {
        runOnServerThread(() -> findEntity(npc).ifPresent(entity -> presentation.apply(entity, displayNameJson, titleJson, appearance)));
    }

    @Override
    public void applyNpcAbilities(NpcHandle npc, NpcAbilities abilities) {
        runOnServerThread(() -> findEntity(npc).ifPresent(entity -> AbilityStage.apply(entity, abilities)));
    }

    @Override
    public void clearNpcPresentation(NpcHandle npc, String displayNameJson) {
        runOnServerThread(() -> findEntity(npc).ifPresent(entity -> presentation.clear(entity, displayNameJson)));
    }

    @Override
    public void protectNpc(NpcHandle npc, boolean invulnerable, boolean persistent) {
        runOnServerThread(() -> findEntity(npc).ifPresent(entity -> NpcProtection.apply(entity, invulnerable, persistent)));
    }

    @Override
    public void unprotectNpc(NpcHandle npc) {
        runOnServerThread(() -> findEntity(npc).ifPresent(NpcProtection::clear));
    }

    @Override
    public RespawnResult respawnNpc(RespawnRequest request) {
        return NpcRespawner.respawn(runtime, server, request);
    }

    @Override
    public int npcLife(NpcHandle npc) {
        return findEntity(npc).map(NpcRespawner::life).orElse(0);
    }

    @Override
    public void setNpcLife(NpcHandle npc, int life) {
        findEntity(npc).ifPresent(entity -> NpcRespawner.setLife(entity, life));
    }

    @Override
    public void removeNpc(NpcHandle npc) {
        findEntity(npc).ifPresent(Entity::discard);
    }

    @Override
    public void showNpcEquipment(UUID player, NpcHandle npc, Map<String, ItemStackSpec> equipment) {
        ServerPlayer viewer = player(player);
        if (viewer != null) {
            findEntity(npc).ifPresent(entity -> presentation.showEquipment(viewer, entity, equipment));
        }
    }

    @Override
    public void refreshNpcTracking(UUID player) {
        ServerPlayer viewer = player(player);
        if (viewer != null && !viewer.isRemoved()) {
            viewer.serverLevel().getChunkSource().move(viewer);
        }
    }

    @Override
    public void useWand(UUID player, WandTarget target, TbId npcOrNull) {
        runOnServerThread(() -> {
            ServerPlayer online = player(player);
            if (online != null) {
                WandActions.pick(runtime, online, target, npcOrNull);
            }
        });
    }

    @Override
    public void sendChat(UUID player, List<ChatLine> lines) {
        List<ChatLine> copy = List.copyOf(lines);
        runOnServerThread(() -> {
            ServerPlayer online = player(player);
            if (online != null) {
                for (ChatLine line : copy) {
                    online.sendSystemMessage(McText.chat(line));
                }
            }
        });
    }

    @Override
    public boolean structureExists(String selector) {
        return McPieces.exists(server.registryAccess().registryOrThrow(Registries.STRUCTURE), selector);
    }

    @Override
    public List<PieceFrame> piecesAt(UUID player) {
        ServerPlayer online = player(player);
        return online == null ? List.of() : McPieces.at(online);
    }

    @Override
    public Optional<String> datapackOf(String category, TbId id) {
        TbId file = id.withPath(ContentCategories.ROOT + "/" + category + "/" + id.path() + ".json");
        return server.getResourceManager().getResource(McIds.toLocation(file)).map(Resource::sourcePackId);
    }

    @Override
    public Summoned summonNpc(UUID player, TbId npc) {
        ServerPlayer online = player(player);
        if (online == null || !(online.level() instanceof ServerLevel level)) {
            return new Summoned(false, "The player is not in a world");
        }
        EntityType<?> type = TalkboxObjects.npcEntityType();
        Vec3 look = Vec3.directionFromRotation(0f, online.getYRot());
        Vec3 ahead = online.position().add(look.x * SUMMON_DISTANCE, 0, look.z * SUMMON_DISTANCE);
        Vec3 place = level.noCollision(type.getDimensions().makeBoundingBox(ahead)) ? ahead : online.position();
        CommandFeedback made = SummonCommand.spawn(level, place, online.getYRot() + 180f, type, npc);
        return new Summoned(made.success(), String.join(". ", made.lines()));
    }

    @Override
    public Optional<Spot> spotOf(UUID player) {
        ServerPlayer online = player(player);
        if (online == null) {
            return Optional.empty();
        }
        Vec3 at = online.position();
        String dimension = online.level().dimension().location().toString();
        HitResult hit = online.pick(SPOT_REACH, 0f, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            return Optional.of(new Spot(at.x, at.y, at.z, dimension, true, pos.getX(), pos.getY(), pos.getZ()));
        }
        return Optional.of(new Spot(at.x, at.y, at.z, dimension, false, 0, 0, 0));
    }

    @Override
    public boolean askToOpen(String address) {
        return EditorLink.ask(address);
    }

    @Override
    public Path worldDatapacksFolder() {
        return server.getWorldPath(LevelResource.DATAPACK_DIR).normalize().toAbsolutePath();
    }

    @Override
    public long gameTime() {
        ServerLevel overworld = server.overworld();
        return overworld == null ? 0L : overworld.getGameTime();
    }

    @Override
    public Path worldDataRoot() {
        return server.getWorldPath(LevelResource.ROOT).resolve(WORLD_DATA_FOLDER).normalize().toAbsolutePath();
    }

    @Override
    public Path gameDirectory() {
        return runtime.loader().gameDirectory();
    }

    @Override
    public Path configDirectory() {
        return runtime.loader().configDirectory();
    }

    @Override
    public void runOnServerThread(Runnable task) {
        if (server.isSameThread()) {
            task.run();
        } else {
            server.execute(task);
        }
    }

    @Override
    public TbLog log() {
        return runtime.log();
    }

    public List<ServerPlayer> players() {
        return server.getPlayerList().getPlayers();
    }
}
