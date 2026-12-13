package com.craisinlord.talkbox.mc.quest;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.server.McPieces;
import com.craisinlord.talkbox.mc.interact.WorldEvents;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class QuestEvents {
    private QuestEvents() {}

    public static void killed(Entity killer, Entity victim) {
        if (killer instanceof ServerPlayer player && victim != null && victim != player) {
            post(player, new QuestEvent.Kill(McIds.fromLocation(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType())),
                    tags(victim.getType().builtInRegistryHolder().tags())));
        }
    }

    public static void crafted(Player crafter, ItemStack stack, int count) {
        if (crafter instanceof ServerPlayer player && !stack.isEmpty() && count > 0) {
            post(player, new QuestEvent.Craft(McIds.fromLocation(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                    tags(stack.typeHolder().tags()), count));
        }
    }

    public static void advancementEarned(Player earner, AdvancementHolder advancement) {
        if (earner instanceof ServerPlayer player && advancement != null) {
            post(player, new QuestEvent.AdvancementEarned(McIds.fromLocation(advancement.id())));
            WorldEvents.advancementEarned(player, advancement);
        }
    }

    public static void blockInteracted(ServerPlayer player, BlockState state, TbId boundNpcOrNull) {
        post(player, new QuestEvent.BlockInteract(McIds.fromLocation(BuiltInRegistries.BLOCK.getKey(state.getBlock())),
                tags(state.typeHolder().tags()), boundNpcOrNull));
    }

    public static QuestEvent.Move movement(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos pos = player.blockPosition();
        TbId biome = level.getBiome(pos).unwrapKey().map(key -> McIds.fromLocation(key.identifier())).orElse(null);
        return new QuestEvent.Move(McIds.fromLocation(level.dimension().identifier()), player.getX(), player.getY(), player.getZ(),
                biome, () -> structures(level, pos), selectors -> McPieces.around(level, pos, selectors));
    }

    public static void post(ServerPlayer player, QuestEvent event) {
        if (Talkbox.isInitialized()) {
            Talkbox.runtime().questEvent(player, event);
        }
    }

    private static Set<TbId> structures(ServerLevel level, BlockPos pos) {
        Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        return level.structureManager().getAllStructuresAt(pos).keySet().stream()
                .filter(structure -> !level.structureManager().getStructureAt(pos, structure).getPieces().isEmpty())
                .map(registry::getKey)
                .filter(key -> key != null)
                .map(McIds::fromLocation)
                .collect(Collectors.toSet());
    }

    private static <T> Set<TbId> tags(Stream<TagKey<T>> tags) {
        return tags.map(tag -> McIds.fromLocation(tag.location())).collect(Collectors.toSet());
    }
}
