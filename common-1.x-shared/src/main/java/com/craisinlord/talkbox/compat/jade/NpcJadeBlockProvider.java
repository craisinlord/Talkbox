package com.craisinlord.talkbox.compat.jade;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.binding.BlockHandles;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public final class NpcJadeBlockProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final NpcJadeBlockProvider INSTANCE = new NpcJadeBlockProvider();

    private static final ResourceLocation UID = McIds.talkbox("npc_block");

    private NpcJadeBlockProvider() {}

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        NpcJadeTooltip.appendBlock(tooltip, accessor);
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        Player player = accessor.getPlayer();
        Level level = accessor.getLevel();
        if (player == null || level == null || accessor.getPosition() == null || !Talkbox.isInitialized()) {
            return;
        }
        String handle = BlockHandles.of(level, accessor.getPosition());
        Optional<TbId> npc = Talkbox.runtime().hooks().blockBinding(handle);
        npc.ifPresent(id -> NpcJadeData.write(data, NpcHandle.block(id, handle), player));
    }
}
