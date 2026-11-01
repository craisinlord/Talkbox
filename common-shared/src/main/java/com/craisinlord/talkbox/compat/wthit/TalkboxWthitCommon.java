package com.craisinlord.talkbox.compat.wthit;

import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;

public final class TalkboxWthitCommon implements IWailaCommonPlugin {
    @Override
    public void register(ICommonRegistrar registrar) {
        registrar.entityData(NpcWthitServerData.ENTITY, LivingEntity.class);
        registrar.blockData(NpcWthitServerData.BLOCK, Block.class);
    }
}
