package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.world.HeldStack;
import com.craisinlord.talkbox.core.world.ItemGroup;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.WorldView;
import com.craisinlord.talkbox.mc.McIds;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import java.util.List;

public final class McWorldView implements WorldView {
    public static final long TICKS_PER_DAY = 24_000L;
    public static final TbId UNKNOWN_BIOME = TbId.of("minecraft", "the_void");

    private final McServerPlatform platform;
    private final UUID playerId;
    private final NpcHandle npc;

    public McWorldView(McServerPlatform platform, UUID playerId, NpcHandle npc) {
        this.platform = platform;
        this.playerId = playerId;
        this.npc = npc;
    }

    private ServerPlayer player() {
        return playerId == null ? null : platform.player(playerId);
    }

    private MinecraftServer server() {
        return platform.server();
    }

    private Level level() {
        ServerPlayer player = player();
        if (player != null) {
            return player.level();
        }
        Entity body = npcEntity();
        return body != null ? body.level() : server().overworld();
    }

    private Entity npcEntity() {
        return playerId == null && npc != null ? platform.findEntity(npc).orElse(null) : null;
    }

    @Override
    public Optional<HeldStack> heldItem() {
        ServerPlayer player = player();
        if (player == null) {
            return Optional.empty();
        }
        int count = player.getMainHandItem().getCount();
        return platform.heldItem(playerId).map(held -> new HeldStack(held.item(), held.tags(), count));
    }

    @Override
    public int countItems(ItemMatcher matcher) {
        ServerPlayer player = player();
        return player == null ? 0 : PlayerItems.count(player, platform.itemMatching().predicate(matcher));
    }

    @Override
    public int countStoredItems(ItemMatcher matcher) {
        ServerPlayer player = player();
        return player == null ? 0 : PlayerItems.countStored(player, platform.itemMatching().predicate(matcher));
    }

    @Override
    public List<ItemGroup> findItems(ItemMatcher matcher, int count) {
        ServerPlayer player = player();
        return player == null ? List.of() : PlayerItems.find(player, platform.itemMatching().predicate(matcher), count);
    }

    @Override
    public boolean hasAdvancement(TbId advancement) {
        ServerPlayer player = player();
        if (player == null) {
            return false;
        }
        Advancement holder = server().getAdvancements().getAdvancement(McIds.toLocation(advancement));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    @Override
    public int killCount(TbId entityType) {
        ServerPlayer player = player();
        if (player == null) {
            return 0;
        }
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(McIds.toLocation(entityType));
        return type.map(value -> player.getStats().getValue(Stats.ENTITY_KILLED, value)).orElse(0);
    }

    @Override
    public int statistic(TbId statType, TbId value) {
        ServerPlayer player = player();
        if (player == null) {
            return 0;
        }
        StatType<?> type = BuiltInRegistries.STAT_TYPE.get(McIds.toLocation(statType));
        return type == null ? 0 : statValue(player, type, McIds.toLocation(value));
    }

    private static <T> int statValue(ServerPlayer player, StatType<T> type, ResourceLocation id) {
        return type.getRegistry().getOptional(id).map(value -> player.getStats().getValue(type, value)).orElse(0);
    }

    @Override
    public OptionalInt score(String objectiveName) {
        Scoreboard scoreboard = server().getScoreboard();
        Objective objective = scoreboard.getObjective(objectiveName);
        if (objective == null) {
            return OptionalInt.empty();
        }
        String holder = holder();
        if (holder == null || !scoreboard.hasPlayerScore(holder, objective)) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(scoreboard.getOrCreatePlayerScore(holder, objective).getScore());
    }

    private String holder() {
        ServerPlayer player = player();
        if (player != null) {
            return player.getScoreboardName();
        }
        return playerId == null ? null : platform.playerName(playerId).orElse(null);
    }

    @Override
    public long dayTime() {
        Level level = level();
        return level == null ? 0L : level.getDayTime() % TICKS_PER_DAY;
    }

    @Override
    public long questDayTime() {
        return server().overworld().getDayTime() % TICKS_PER_DAY;
    }

    @Override
    public long day() {
        return server().overworld().getDayTime() / TICKS_PER_DAY;
    }

    @Override
    public TbId dimension() {
        Level level = level();
        return McIds.fromLocation(level == null ? Level.OVERWORLD.location() : level.dimension().location());
    }

    @Override
    public TbId biome() {
        ServerPlayer player = player();
        Entity anchor = player != null ? player : npcEntity();
        if (anchor == null) {
            return UNKNOWN_BIOME;
        }
        return anchor.level().getBiome(anchor.blockPosition()).unwrapKey()
                .map(key -> McIds.fromLocation(key.location()))
                .orElse(UNKNOWN_BIOME);
    }

    @Override
    public boolean isRaining() {
        Level level = level();
        return level != null && level.isRaining();
    }

    @Override
    public boolean isThundering() {
        Level level = level();
        return level != null && level.isThundering();
    }

    @Override
    public int experienceLevel() {
        ServerPlayer player = player();
        return player == null ? 0 : player.experienceLevel;
    }

    @Override
    public boolean testPredicate(TbId predicate) {
        ServerPlayer player = player();
        if (player == null) {
            return false;
        }
        Optional<LootItemCondition> condition = Optional.ofNullable(server().getLootData().getElement(LootDataType.PREDICATE, McIds.toLocation(predicate)));
        if (condition.isEmpty()) {
            platform.log().warn("Unknown predicate " + predicate);
            return false;
        }
        ServerLevel level = player.serverLevel();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.COMMAND);
        LootContext context = new LootContext.Builder(params).create(null);
        context.pushVisitedElement(LootContext.createVisitedEntry(condition.get()));
        return condition.get().test(context);
    }

    @Override
    public boolean isModLoaded(String modId) {
        return platform.runtime().loader().isModLoaded(modId);
    }

    @Override
    public double distanceToNpc() {
        return npc == null || playerId == null ? 0.0 : platform.distanceTo(playerId, npc);
    }
}
