package com.craisinlord.talkbox.compat.wthit;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.TalkboxClientState;
import com.craisinlord.talkbox.compat.jade.NpcJadeData;
import com.craisinlord.talkbox.core.client.npc.TooltipText;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.text.McText;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IEntityAccessor;
import mcp.mobius.waila.api.IEntityComponentProvider;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.WailaConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

final class NpcWthitTooltip {
    static final String TALK_HINT = "jade.talkbox.talk_hint";
    static final IEntityComponentProvider ENTITY = new EntityProvider();
    static final IBlockComponentProvider BLOCK = new BlockProvider();

    private NpcWthitTooltip() {}

    private static final class EntityProvider implements IEntityComponentProvider {
        @Override
        public void appendHead(ITooltip tooltip, IEntityAccessor accessor, IPluginConfig config) {
            Entity entity = accessor.getEntity();
            if (!(entity instanceof TalkboxNpcEntity npc) || npc.npcId().isEmpty()) {
                return;
            }
            CompoundTag data = accessor.getData().raw();
            Component name = perPlayer(data, NpcJadeData.TAG_NAME, npc.displayNameRaw(), accessor.getLevel());
            if (!isBlank(name)) {
                tooltip.setLine(WailaConstants.OBJECT_NAME_TAG, name.copy().withStyle(ChatFormatting.WHITE));
            }
        }

        @Override
        public void appendBody(ITooltip tooltip, IEntityAccessor accessor, IPluginConfig config) {
            Entity entity = accessor.getEntity();
            CompoundTag data = accessor.getData().raw();
            boolean serverKnows = data.contains(NpcJadeData.TAG_NPC);
            if (entity instanceof TalkboxNpcEntity npc) {
                if (npc.npcId().isEmpty()) {
                    return;
                }
                addIfPresent(tooltip, perPlayer(data, NpcJadeData.TAG_TITLE, npc.titleRaw(), accessor.getLevel()), true);
                if (npc.isTalking()) {
                    return;
                }
            } else if (serverKnows) {
                addIfPresent(tooltip, text(data, NpcJadeData.TAG_TITLE, accessor.getLevel()), true);
            } else {
                return;
            }
            addTalkHint(tooltip, accessor.getPlayer(), data, serverKnows);
        }
    }

    private static final class BlockProvider implements IBlockComponentProvider {
        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getData().raw();
            if (!data.contains(NpcJadeData.TAG_NPC)) {
                return;
            }
            addIfPresent(tooltip, text(data, NpcJadeData.TAG_NAME, accessor.getLevel()), false);
            addIfPresent(tooltip, text(data, NpcJadeData.TAG_TITLE, accessor.getLevel()), true);
            addTalkHint(tooltip, accessor.getPlayer(), data, true);
        }
    }

    private static void addTalkHint(ITooltip tooltip, Player player, CompoundTag data, boolean serverKnows) {
        boolean talkable = serverKnows && data.getBooleanOr(NpcJadeData.TAG_TALK, false);
        if (talkable && canTalk(player)) {
            tooltip.addLine(Component.translatable(TALK_HINT).withStyle(ChatFormatting.GRAY));
        }
    }

    private static Component text(CompoundTag data, String tag, Level level) {
        String raw = data.getStringOr(tag, "");
        return McText.parse(raw, level == null ? null : level.registryAccess());
    }

    private static Component perPlayer(CompoundTag data, String tag, String plate, Level level) {
        String raw = TooltipText.choose(data.contains(NpcJadeData.TAG_NAME), data.getStringOr(tag, ""), plate);
        return McText.parse(raw, level == null ? null : level.registryAccess());
    }

    private static boolean isBlank(Component line) {
        return line == null || line.getString().isBlank();
    }

    private static void addIfPresent(ITooltip tooltip, Component line, boolean secondary) {
        if (isBlank(line)) {
            return;
        }
        tooltip.addLine(secondary ? line.copy().withStyle(ChatFormatting.GRAY) : line);
    }

    private static boolean canTalk(Player player) {
        if (player == null || player.isSpectator()) {
            return false;
        }
        TalkboxClientState state = TalkboxClient.state();
        return state == null || !state.controller().conversation().isActive();
    }
}
