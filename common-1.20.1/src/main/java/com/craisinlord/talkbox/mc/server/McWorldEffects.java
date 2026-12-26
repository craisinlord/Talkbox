package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.mc.McIds;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public final class McWorldEffects implements WorldEffects {
    public static final int COMMAND_PERMISSION_LEVEL = 2;

    private final McServerPlatform platform;
    private final UUID playerId;
    private final NpcHandle npc;

    public McWorldEffects(McServerPlatform platform, UUID playerId, NpcHandle npc) {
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

    @Override
    public List<ReceivedItem> giveItem(ItemStackSpec stack) {
        ServerPlayer player = player();
        if (player == null) {
            platform.log().warn("Cannot give " + stack.item() + " to offline player " + playerId);
            return List.of();
        }
        return platform.itemMatching().template(stack).map(template -> {
            PlayerItems.give(player, template, stack.count());
            return List.of(PlayerItems.received(template, stack.count()));
        }).orElse(List.of());
    }

    @Override
    public boolean canGiveItem(ItemStackSpec stack) {
        return platform.itemMatching().template(stack).filter(template -> !template.isEmpty()).isPresent();
    }

    @Override
    public int takeHeldItem(int count) {
        ServerPlayer player = player();
        if (player == null || count <= 0) {
            return 0;
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            return 0;
        }
        int taken = Math.min(count, stack.getCount());
        if (!player.getAbilities().instabuild) {
            stack.shrink(taken);
        }
        return taken;
    }

    @Override
    public int takeItems(ItemMatcher matcher, int count) {
        ServerPlayer player = player();
        if (player == null || count <= 0) {
            return 0;
        }
        return PlayerItems.take(player, platform.itemMatching().predicate(matcher), count);
    }

    @Override
    public boolean takeAllItems(List<ItemTake> takes) {
        ServerPlayer player = player();
        if (player == null) {
            return false;
        }
        List<Predicate<ItemStack>> predicates = new ArrayList<>(takes.size());
        int[] counts = new int[takes.size()];
        for (int i = 0; i < counts.length; i++) {
            predicates.add(platform.itemMatching().predicate(takes.get(i).matcher()));
            counts[i] = takes.get(i).count();
        }
        return PlayerItems.takeAll(player, predicates, counts);
    }

    @Override
    public List<ReceivedItem> giveLootTable(TbId lootTable) {
        ServerPlayer player = player();
        if (player == null) {
            return List.of();
        }
        LootTable table = server().getLootData().getLootTable(McIds.toLocation(lootTable));
        if (table == LootTable.EMPTY) {
            platform.log().warn("Unknown or empty loot table " + lootTable);
            return List.of();
        }
        LootParams params = new LootParams.Builder(player.serverLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.GIFT);
        List<ReceivedItem> received = new ArrayList<>();
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) {
                received.add(PlayerItems.received(stack, stack.getCount()));
                PlayerItems.give(player, stack);
            }
        }
        return received;
    }

    @Override
    public void giveExperience(int points, boolean levels) {
        ServerPlayer player = player();
        if (player == null) {
            return;
        }
        if (levels) {
            player.giveExperienceLevels(points);
        } else {
            player.giveExperiencePoints(points);
        }
    }

    @Override
    public void runCommand(String command, boolean asPlayer) {
        ServerPlayer player = player();
        CommandSourceStack source;
        if (asPlayer) {
            if (player == null) {
                return;
            }
            source = player.createCommandSourceStack();
        } else {
            source = serverSource(player);
        }
        server().getCommands().performPrefixedCommand(source, command);
    }

    @Override
    public void runFunction(TbId function) {
        ResourceLocation id = McIds.toLocation(function);
        server().getFunctions().get(id).ifPresentOrElse(
                found -> server().getFunctions().execute(found, serverSource(player())),
                () -> platform.log().warn("Unknown function " + id));
    }

    private CommandSourceStack serverSource(ServerPlayer player) {
        CommandSourceStack source = server().createCommandSourceStack()
                .withPermission(COMMAND_PERMISSION_LEVEL)
                .withSuppressedOutput();
        if (player == null) {
            return source;
        }
        return source.withEntity(player)
                .withLevel(player.serverLevel())
                .withPosition(player.position())
                .withRotation(player.getRotationVector());
    }

    @Override
    public void playSound(TbId sound, float volume, float pitch) {
        ServerPlayer player = player();
        if (player == null) {
            return;
        }
        ResourceLocation id = McIds.toLocation(sound);
        Holder<SoundEvent> holder = BuiltInRegistries.SOUND_EVENT
                .getHolder(ResourceKey.create(Registries.SOUND_EVENT, id))
                .<Holder<SoundEvent>>map(reference -> reference)
                .orElseGet(() -> Holder.direct(SoundEvent.createVariableRangeEvent(id)));
        player.connection.send(new ClientboundSoundPacket(holder, SoundSource.NEUTRAL,
                player.getX(), player.getY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
    }

    @Override
    public void grantAdvancement(TbId advancement) {
        ServerPlayer player = player();
        if (player == null) {
            return;
        }
        Advancement holder = server().getAdvancements().getAdvancement(McIds.toLocation(advancement));
        if (holder == null) {
            platform.log().warn("Unknown advancement " + advancement);
            return;
        }
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        List<String> remaining = new ArrayList<>();
        progress.getRemainingCriteria().forEach(remaining::add);
        remaining.forEach(criterion -> player.getAdvancements().award(holder, criterion));
    }

    @Override
    public void showToast(String titleKeyOrText, String subtitleKeyOrText, ItemStackSpec icon) {
        platform.runtime().toast(playerId, titleKeyOrText, subtitleKeyOrText, icon == null ? null : icon.item());
    }

    @Override
    public void npcGesture(String gesture) {
        npcGesture(gesture, GestureCatalog.DEFAULT_TICKS);
    }

    @Override
    public void npcGesture(String gesture, int ticks) {
        if (npc == null) {
            platform.log().debug("Gesture " + gesture + " has no NPC to show on");
            return;
        }
        platform.stage().gesture(npc, gesture, ticks);
    }

    @Override
    public void npcEmote(String emote) {
        if (npc == null) {
            platform.log().debug("Emote " + emote + " has no NPC to show on");
            return;
        }
        platform.runtime().npcEmote(npc, emote, EmoteCatalog.OWN_TICKS);
    }
}
