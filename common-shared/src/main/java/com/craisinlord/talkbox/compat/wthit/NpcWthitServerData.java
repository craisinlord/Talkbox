package com.craisinlord.talkbox.compat.wthit;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.compat.jade.NpcJadeData;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.mc.binding.BlockHandles;
import java.util.Optional;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

final class NpcWthitServerData {
    static final IDataProvider<Entity> ENTITY = NpcWthitServerData::appendEntity;
    static final IDataProvider<BlockEntity> BLOCK = NpcWthitServerData::appendBlock;

    private NpcWthitServerData() {}

    private static void appendEntity(IDataWriter data, IServerAccessor<Entity> accessor, IPluginConfig config) {
        Entity entity = accessor.getTarget();
        ServerPlayer player = accessor.getPlayer();
        if (entity == null || player == null || !Talkbox.isInitialized()) {
            return;
        }
        Optional<NpcHandle> handle = Talkbox.runtime().bindings().handle(entity);
        handle.ifPresent(found -> NpcJadeData.write(data.raw(), found, player));
    }

    private static void appendBlock(IDataWriter data, IServerAccessor<BlockEntity> accessor, IPluginConfig config) {
        ServerPlayer player = accessor.getPlayer();
        Level level = accessor.getLevel();
        HitResult hit = accessor.getHitResult();
        if (player == null || level == null || !(hit instanceof BlockHitResult blockHit) || !Talkbox.isInitialized()) {
            return;
        }
        String handle = BlockHandles.of(level, blockHit.getBlockPos());
        Optional<TbId> npc = Talkbox.runtime().hooks().blockBinding(handle);
        npc.ifPresent(id -> NpcJadeData.write(data.raw(), NpcHandle.block(id, handle), player));
    }
}
