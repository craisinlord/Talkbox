package com.craisinlord.talkbox.compat.jade;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.TalkboxClientState;
import com.craisinlord.talkbox.client.entity.NpcLabelRenderer;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.journal.RelationshipEntry;
import com.craisinlord.talkbox.core.client.npc.TooltipText;
import com.craisinlord.talkbox.core.net.message.MarkerKind;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.text.McText;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.theme.IThemeHelper;

final class NpcJadeTooltip {
    static final String TALK_HINT = "jade.talkbox.talk_hint";

    private NpcJadeTooltip() {}

    static void append(ITooltip tooltip, EntityAccessor accessor) {
        Entity entity = accessor.getEntity();
        CompoundTag data = accessor.getServerData();
        boolean serverKnows = data.contains(NpcJadeData.TAG_NPC);
        if (entity instanceof TalkboxNpcEntity npc) {
            if (npc.npcId().isEmpty()) {
                return;
            }
            Component name = perPlayer(data, NpcJadeData.TAG_NAME, npc.displayNameRaw(), accessor.getLevel());
            if (!isBlank(name)) {
                tooltip.replace(JadeIds.CORE_OBJECT_NAME, IThemeHelper.get().title(name));
            }
            addIfPresent(tooltip, perPlayer(data, NpcJadeData.TAG_TITLE, npc.titleRaw(), accessor.getLevel()), true);
            addStatus(tooltip, npc);
            if (npc.isTalking()) {
                return;
            }
        } else if (serverKnows) {
            addIfPresent(tooltip, text(data, NpcJadeData.TAG_TITLE, accessor.getLevel()), true);
        } else {
            return;
        }
        addTalkHint(tooltip, accessor, data, serverKnows);
    }

    static void appendBlock(ITooltip tooltip, BlockAccessor accessor) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(NpcJadeData.TAG_NPC)) {
            return;
        }
        addIfPresent(tooltip, text(data, NpcJadeData.TAG_NAME, accessor.getLevel()), false);
        addIfPresent(tooltip, text(data, NpcJadeData.TAG_TITLE, accessor.getLevel()), true);
        addTalkHint(tooltip, accessor, data, true);
    }

    private static void addTalkHint(ITooltip tooltip, Accessor<?> accessor, CompoundTag data, boolean serverKnows) {
        boolean talkable = serverKnows ? data.getBoolean(NpcJadeData.TAG_TALK) : !accessor.isServerConnected();
        if (talkable && canTalk(accessor.getPlayer())) {
            tooltip.add(Component.translatable(TALK_HINT).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void addStatus(ITooltip tooltip, TalkboxNpcEntity npc) {
        if (!TalkboxClient.ready() || !NpcLabelRenderer.showsPlate(npc)) {
            return;
        }
        MutableComponent status = Component.empty();
        MarkerKind marker = NpcLabelRenderer.markerFor(npc);
        String symbol = NpcLabelRenderer.symbolFor(marker);
        if (symbol != null) {
            status.append(Component.literal(symbol).withStyle(Style.EMPTY.withBold(true).withColor(NpcLabelRenderer.colorFor(marker) & 0xFFFFFF)));
        }
        String tier = relationshipTier(npc);
        if (tier != null) {
            status.append(symbol == null ? "" : " ").append(IThemeHelper.get().info(tier));
        }
        if (!status.getSiblings().isEmpty()) {
            tooltip.add(status);
        }
    }

    private static String relationshipTier(TalkboxNpcEntity npc) {
        TbId id = McIds.parseId(npc.npcId());
        for (RelationshipEntry entry : TalkboxClient.state().controller().journal().relationships()) {
            if (entry.isNpc() && entry.id().equals(id)) {
                return entry.tierName().isEmpty() ? null : entry.tierName();
            }
        }
        return null;
    }

    private static Component text(CompoundTag data, String tag, Level level) {
        String raw = data.getString(tag);
        return McText.parse(raw, level == null ? null : level.registryAccess());
    }

    private static Component perPlayer(CompoundTag data, String tag, String plate, Level level) {
        String raw = TooltipText.choose(data.contains(NpcJadeData.TAG_NAME), data.getString(tag), plate);
        return McText.parse(raw, level == null ? null : level.registryAccess());
    }

    private static boolean isBlank(Component line) {
        return line == null || line.getString().isBlank();
    }

    private static void addIfPresent(ITooltip tooltip, Component line, boolean secondary) {
        if (isBlank(line)) {
            return;
        }
        tooltip.add(secondary ? line.copy().withStyle(ChatFormatting.GRAY) : line);
    }

    private static boolean canTalk(Player player) {
        if (player == null || player.isSpectator()) {
            return false;
        }
        TalkboxClientState state = TalkboxClient.state();
        return state == null || !state.controller().conversation().isActive();
    }
}
